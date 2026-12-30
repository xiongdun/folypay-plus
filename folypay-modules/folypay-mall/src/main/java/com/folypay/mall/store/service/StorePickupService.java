package com.folypay.mall.store.service;

import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.store.domain.StoreDeliveryRequest;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.mapper.StoreDeliveryRequestMapper;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 提车核销：核对身份与首付、提交提车 VIN、校验车辆并沿用既有交付/用信链路。 */
@Service
@RequiredArgsConstructor
public class StorePickupService {
    private static final String VIN_PATTERN = "[A-HJ-NPR-Z0-9]{17}";

    private final StoreAccessService accessService;
    private final StoreOrderService orderService;
    private final StoreEvidenceService evidenceService;
    private final StoreEvidenceMapper evidenceMapper;
    private final StoreDeliveryService deliveryService;
    private final StoreDeliveryRequestMapper deliveryRequestMapper;
    private final MallOrderMapper orderMapper;
    private final StoreAuditService auditService;
    private final List<StoreChannelAdapter> channelAdapters;
    private final StoreWorkbenchProperties properties;

    @Lock4j(keys = {"#orderNo"})
    @Transactional(rollbackFor = Exception.class)
    public StoreWorkbenchModels.DeliveryResponse confirmPickup(String orderNo,
                                                                StoreWorkbenchModels.PickupRequest request) {
        StoreSession session = accessService.require("store:delivery:create");
        MallOrder order = orderService.requireOrder(orderNo, session.storeId());
        if (order.getPurchaseProcessId() != null) {
            throw new ServiceException("流程订单请使用销售流程交付并等待客户确认");
        }
        if (request == null || StringUtils.isBlank(request.getDeliveryRequestId())) {
            throw new ServiceException("交付请求号不能为空");
        }
        StoreDeliveryRequest existing = deliveryRequestMapper.selectOne(QueryBuilder.lambda(StoreDeliveryRequest.class)
            .eq(true, StoreDeliveryRequest::getOrderId, order.getOrderId())
            .eq(true, StoreDeliveryRequest::getDeliveryRequestId, request.getDeliveryRequestId()).build());
        if (existing != null) {
            return deliveryService.get(orderNo, request.getDeliveryRequestId());
        }
        if (!Boolean.TRUE.equals(request.getIdentityConfirmed())
            || !Boolean.TRUE.equals(request.getDownPaymentConfirmed())) {
            throw new ServiceException("请先勾选已核对客户本人身份和已收到首付款");
        }
        String vin = request.getVin() == null ? null : request.getVin().trim().toUpperCase();
        if (StringUtils.isBlank(vin) || !vin.matches(VIN_PATTERN)) {
            throw new ServiceException("请输入有效的17位车辆识别码VIN（不含I/O/Q）");
        }
        if (useFoal(order)) {
            validateFoalVehicle(order, vin);
        }
        StoreEvidence latest = evidenceMapper.findLatest(order.getOrderId());
        int currentVersion = latest == null ? 0 : latest.getVersion();
        if (latest != null && ("LOCKED".equals(latest.getStatus()) || "CORRECTION".equals(latest.getStatus()))) {
            throw new ServiceException("证据已锁定，当前订单已完成或需补正");
        }
        StoreWorkbenchModels.EvidenceRequest evidenceRequest = new StoreWorkbenchModels.EvidenceRequest();
        evidenceRequest.setExpectedVersion(currentVersion);
        evidenceRequest.setVin(vin);
        evidenceRequest.setEmergencyContactName(trimToNull(request.getEmergencyContactName()));
        evidenceRequest.setEmergencyContactPhone(trimToNull(request.getEmergencyContactPhone()));
        evidenceRequest.setEmergencyContactRelationship(trimToNull(request.getEmergencyContactRelationship()));
        evidenceService.saveEvidence(orderNo, evidenceRequest, false);
        boolean assistedInstallment = "STORE_ASSISTED".equals(order.getSource())
            && com.folypay.mall.enums.PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            && order.getDownPayment() != null && order.getDownPayment().signum() > 0;
        var pickupUpdate = Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getVehicleVin, vin)
            .eq(MallOrder::getOrderId, order.getOrderId());
        if (assistedInstallment) {
            pickupUpdate.set(MallOrder::getDownPaymentStatus, "SUCCESS");
        }
        orderMapper.update(null, pickupUpdate);
        order.setVehicleVin(vin);
        if (assistedInstallment) {
            order.setDownPaymentStatus("SUCCESS");
        }
        StoreWorkbenchModels.PrecheckResponse precheck = evidenceService.precheck(orderNo);
        if (!precheck.isCanDeliver()) {
            String reason = !precheck.getBlockers().isEmpty()
                ? String.join(",", precheck.getBlockers()) : String.join(",", precheck.getMissingItems());
            throw new ServiceException("提车核销前置条件未满足:" + reason);
        }
        String detail = "vin=" + vin + ",emergencyContact=" + (evidenceRequest.getEmergencyContactName() != null);
        auditService.record(session, order.getOrderId(), request.getDeliveryRequestId(), "PICKUP_CONFIRM",
            precheck.getEvidenceVersion(), order.getStatus(), "ACCEPTED", null, detail);
        return deliveryService.confirmPickup(orderNo, command(request, precheck.getEvidenceVersion(),
            precheck.getConfirmationToken()), true, true);
    }

    private boolean useFoal(MallOrder order) {
        if (order == null) return false;
        if ("FOAL".equals(order.getSource())) return true;
        return "STORE_ASSISTED".equals(order.getSource())
            && properties != null && "FOAL".equalsIgnoreCase(properties.getEmployeeChannel());
    }

    private void validateFoalVehicle(MallOrder order, String vin) {
        StoreChannelAdapter adapter = channelAdapters.stream()
            .filter(item -> "FOAL".equals(item.channel())).findFirst()
            .orElseThrow(() -> new ServiceException("FOAL渠道适配未启用"));
        try {
            if (!adapter.validateVehicle(order.getOrderNo(), vin)) {
                throw new ServiceException("VIN校验失败：渠道车辆记录不一致，请核对钢印后修改VIN重试");
            }
        } catch (RuntimeException exception) {
            auditService.recordIndependent(new StoreSession(null, order.getStoreId(), java.util.Set.of()),
                order.getOrderId(), null, "VIN_VALIDATE_FAIL", null, null, "FAILED", null,
                "FOAL_VEHICLE_VERIFICATION_FAILED");
            throw new ServiceException("VIN校验失败：渠道车辆记录不一致，请核对钢印后修改VIN重试");
        }
    }

    private StoreWorkbenchModels.DeliveryCommand command(StoreWorkbenchModels.PickupRequest request,
                                                         Integer evidenceVersion, String token) {
        StoreWorkbenchModels.DeliveryCommand command = new StoreWorkbenchModels.DeliveryCommand();
        command.setDeliveryRequestId(request.getDeliveryRequestId());
        command.setEvidenceVersion(evidenceVersion);
        command.setConfirmationToken(token);
        return command;
    }

    private String trimToNull(String value) {
        return StringUtils.isBlank(value) ? null : value.trim();
    }
}
