package com.folypay.mall.purchase.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.lock.annotation.Lock4j;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.config.properties.MallPurchaseProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.purchase.domain.MallPurchaseOrderRequest;
import com.folypay.mall.purchase.domain.MallPurchaseOutbox;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.domain.MallPurchaseProcessEvent;
import com.folypay.mall.purchase.domain.bo.PurchaseOrderCreateBo;
import com.folypay.mall.purchase.domain.vo.PurchaseOrderVo;
import com.folypay.mall.purchase.enums.PurchaseLifecycleStatusEnum;
import com.folypay.mall.purchase.enums.PurchaseStageEnum;
import com.folypay.mall.purchase.mapper.MallPurchaseOrderRequestMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.service.impl.MallOrderServiceImpl;
import com.folypay.mall.service.impl.MallStoreServiceImpl;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreSession;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 从已到店销售流程由员工发起全款或分期订单。
 */
@Service
@RequiredArgsConstructor
public class PurchaseOrderService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final String CURRENCY = "MXN";

    private final MallPurchaseProperties purchaseProperties;
    private final MallInstallmentProperties installmentProperties;
    private final StoreAccessService accessService;
    private final MallPurchaseProcessMapper processMapper;
    private final MallPurchaseOrderRequestMapper requestMapper;
    private final MallPurchaseProcessEventMapper eventMapper;
    private final MallPurchaseOutboxService outboxService;
    private final MallOrderMapper orderMapper;
    private final MallOrderItemMapper orderItemMapper;
    private final MallGoodsMapper goodsMapper;
    private final MallStoreMapper storeMapper;
    private final MallOrderServiceImpl orderService;

    @Autowired(required = false)
    private PurchaseOutboxDispatcher outboxDispatcher;

    /**
     * 员工从已到店流程确认商品与付款方式后创建订单；重复请求返回原订单。
     */
    @Lock4j(keys = {"#processNo"})
    @Transactional(rollbackFor = Exception.class)
    public PurchaseOrderVo create(String processNo, PurchaseOrderCreateBo bo) {
        if (!purchaseProperties.isEnabled()) {
            throw new ServiceException("线上线下成交流程暂未开放");
        }
        StoreSession session = accessService.require("store:order:create");
        MallPurchaseProcess process = processMapper.lambda()
            .eq(MallPurchaseProcess::getProcessNo, processNo).one();
        if (process == null || !session.storeId().equals(process.getArrivedStoreId())
            || !session.storeId().equals(process.getTargetStoreId())) {
            throw new ServiceException("流程不存在或不属于当前门店");
        }
        String payType = normalizePayType(bo.getPayType());
        boolean installment = PayTypeEnum.INSTALLMENT.getCode().equals(payType);
        MallPurchaseOrderRequest existing = requestMapper.lambda()
            .eq(MallPurchaseOrderRequest::getProcessId, process.getProcessId())
            .eq(MallPurchaseOrderRequest::getRequestId, bo.getRequestId()).one();
        if (existing != null) {
            String retryHash = payloadHash(process, bo, payType);
            if (!retryHash.equals(existing.getPayloadHash())) {
                throw new ServiceException("相同下单请求号不能提交不同内容");
            }
            return toVo(orderMapper.selectById(existing.getOrderId()), process.getProcessNo());
        }
        if (!PurchaseLifecycleStatusEnum.ACTIVE.getCode().equals(process.getLifecycleStatus())
            || !PurchaseStageEnum.AT_STORE.getCode().equals(process.getCurrentStage())
            || !session.employeeId().equals(process.getCurrentEmployeeId())) {
            throw new ServiceException("当前流程状态不允许发起订单");
        }
        if (installment) {
            if (!installmentProperties.getJourney().isEnabled()) {
                throw new ServiceException("分期新单暂未开放");
            }
            installmentProperties.requireProductId();
        }
        validateBasics(bo, installment);
        MallStore store = storeMapper.selectById(session.storeId());
        if (store == null || !EnableStatusEnum.ENABLE.getCode().equals(store.getStatus())
            || !"1".equals(store.getSupportPickup())) {
            throw new ServiceException("该门店不可到店购买");
        }
        List<MallOrderItem> items = new ArrayList<>();
        MallGoods firstGoods = null;
        BigDecimal total = BigDecimal.ZERO;
        for (AppOrderCreateBo.Item requested : bo.getItems()) {
            MallGoods goods = goodsMapper.selectById(requested.getGoodsId());
            if (goods == null || !GoodsStatusEnum.ON_SHELF.getCode().equals(goods.getStatus())) {
                throw new ServiceException("商品不可购买");
            }
            if (firstGoods == null) {
                firstGoods = goods;
            }
            BigDecimal subtotal = goods.getPrice().multiply(BigDecimal.valueOf(requested.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP);
            total = total.add(subtotal);
            MallOrderItem item = new MallOrderItem();
            item.setOrderItemId(IdWorker.getId());
            item.setGoodsId(goods.getGoodsId());
            item.setGoodsNameEs(goods.getNameEs());
            item.setGoodsNameZh(goods.getNameZh());
            item.setGoodsNameEn(goods.getNameEn());
            item.setImageOssId(goods.getCoverOssId());
            item.setPrice(goods.getPrice());
            item.setQuantity(requested.getQuantity());
            item.setSubtotalAmount(subtotal);
            items.add(item);
        }
        BigDecimal downPayment = installment ? bo.getDownPayment() : null;
        if (installment && (downPayment == null || downPayment.signum() < 0 || downPayment.compareTo(total) >= 0)) {
            throw new ServiceException("首付金额不合法");
        }
        for (MallOrderItem item : items) {
            if (!orderService.deductStock(item.getGoodsId(), item.getQuantity())) {
                throw new ServiceException("库存不足");
            }
        }
        BigDecimal ivaRate = MallStoreServiceImpl.resolveIvaRate(store.getIvaRate());
        BigDecimal subtotal = total.divide(BigDecimal.ONE.add(ivaRate.divide(HUNDRED, 10, RoundingMode.HALF_UP)),
            2, RoundingMode.HALF_UP);
        MallOrder order = new MallOrder();
        order.setOrderId(IdWorker.getId());
        order.setOrderNo("MP" + order.getOrderId());
        order.setPickupCode(nextPickupCode());
        order.setUserId(process.getCustomerUserId());
        order.setStoreId(session.storeId());
        order.setStoreNameEs(store.getNameEs());
        order.setStoreNameZh(store.getNameZh());
        order.setStoreNameEn(store.getNameEn());
        order.setContactName(bo.getContactName());
        order.setContactPhone(bo.getContactPhone());
        order.setVehicleVin(bo.getVehicleVin() == null ? null : bo.getVehicleVin().trim().toUpperCase(java.util.Locale.ROOT));
        order.setTotalAmount(total);
        order.setIvaRate(ivaRate);
        order.setIvaAmount(total.subtract(subtotal));
        order.setSubtotalAmount(subtotal);
        order.setCurrency(CURRENCY);
        order.setInvoiceRequired(invoiceValues(bo).isEmpty() ? "0" : "1");
        order.setInvoiceRfc(bo.getInvoiceRfc());
        order.setInvoiceName(bo.getInvoiceName());
        order.setInvoiceTaxRegime(bo.getInvoiceTaxRegime());
        order.setInvoicePostalCode(bo.getInvoicePostalCode());
        order.setPayType(payType);
        order.setStatus(installment ? OrderStatusEnum.PENDING_CREDIT.getCode() : OrderStatusEnum.UNPAID.getCode());
        if (installment) {
            order.setDownPayment(downPayment);
            order.setInstallmentAmount(total.subtract(downPayment));
            order.setInstallmentTerm(bo.getInstallmentTerm());
        }
        order.setUserRemark(bo.getUserRemark());
        order.setSource("PURCHASE_FLOW");
        order.setEmployeeId(session.employeeId());
        order.setStoreRequestId(bo.getRequestId());
        order.setPurchaseProcessId(process.getProcessId());
        order.setCreateTime(MallTime.now());
        orderMapper.insert(order);
        items.forEach(item -> {
            item.setOrderId(order.getOrderId());
            item.setCreateTime(MallTime.now());
        });
        orderItemMapper.insertBatch(items);
        MallPurchaseOrderRequest request = new MallPurchaseOrderRequest();
        request.setRequestPk(IdWorker.getId());
        request.setRequestId(bo.getRequestId());
        request.setProcessId(process.getProcessId());
        request.setEmployeeId(session.employeeId());
        request.setOrderId(order.getOrderId());
        request.setPayloadHash(payloadHash(process, bo, payType));
        request.setCreateTime(MallTime.now());
        requestMapper.insert(request);
        int moved = processMapper.update(null, Wrappers.<MallPurchaseProcess>lambdaUpdate()
            .set(MallPurchaseProcess::getCurrentStage, PurchaseStageEnum.IN_TRADE.getCode())
            .set(MallPurchaseProcess::getCurrentEmployeeId, session.employeeId())
            .set(MallPurchaseProcess::getUpdateTime, MallTime.now())
            .setSql("version = version + 1")
            .eq(MallPurchaseProcess::getProcessId, process.getProcessId())
            .eq(MallPurchaseProcess::getCurrentStage, PurchaseStageEnum.AT_STORE.getCode())
            .eq(MallPurchaseProcess::getLifecycleStatus, PurchaseLifecycleStatusEnum.ACTIVE.getCode())
            .eq(MallPurchaseProcess::getCurrentEmployeeId, session.employeeId())
            .eq(MallPurchaseProcess::getVersion, process.getVersion()));
        if (moved != 1) {
            throw new ServiceException("流程状态已变化，请刷新后重试");
        }
        event(process, session, bo.getRequestId(), order, "ORDER_CREATED");
        if (installment && firstGoods != null) {
            Map<String, Object> command = new LinkedHashMap<>();
            command.put("orderId", order.getOrderId());
            command.put("orderNo", order.getOrderNo());
            command.put("storeId", order.getStoreId());
            command.put("customerUserId", order.getUserId());
            command.put("goodsId", firstGoods.getGoodsId());
            command.put("goodsName", firstGoods.getNameEs());
            command.put("goodsPrice", order.getTotalAmount());
            command.put("downPayment", order.getDownPayment());
            command.put("applyAmount", order.getInstallmentAmount());
            command.put("term", order.getInstallmentTerm());
            command.put("documentType", bo.getDocumentType());
            command.put("documentNumber", bo.getDocumentNumber());
            command.put("contactName", order.getContactName());
            command.put("contactPhone", order.getContactPhone());
            MallPurchaseOutbox outbox = outboxService.enqueue("CREDIT_DRAFT_REQUESTED", "ORDER", order.getOrderId(),
                order.getOrderNo(), command);
            if (outboxDispatcher != null) {
                outboxDispatcher.dispatchAfterCommit(outbox.getOutboxId());
            }
        }
        return toVo(order, processNo);
    }

    private void validateBasics(PurchaseOrderCreateBo bo, boolean installment) {
        if (bo.getItems() == null || bo.getItems().isEmpty()) {
            throw new ServiceException("购买的商品不能为空");
        }
        for (AppOrderCreateBo.Item item : bo.getItems()) {
            if (item == null || item.getGoodsId() == null || item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new ServiceException("购买数量不合法");
            }
        }
        if (StringUtils.isBlank(bo.getContactName()) || StringUtils.isBlank(bo.getContactPhone())) {
            throw new ServiceException("联系人姓名和电话不能为空");
        }
        List<String> invoice = invoiceValues(bo);
        if (!invoice.isEmpty() && (invoice.size() < 4 || StringUtils.isBlank(bo.getInvoiceRfc()))) {
            throw new ServiceException("发票信息不完整");
        }
        if (installment) {
            if (StringUtils.isBlank(bo.getDocumentType()) || StringUtils.isBlank(bo.getDocumentNumber())) {
                throw new ServiceException("分期支付需填写证件类型与证件号码");
            }
            if (bo.getInstallmentTerm() == null || bo.getInstallmentTerm() <= 0) {
                throw new ServiceException("分期期数不合法");
            }
        }
    }

    private String normalizePayType(String value) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException("付款方式不能为空");
        }
        String normalized = value.trim().toUpperCase(java.util.Locale.ROOT);
        if (PayTypeEnum.CASH_ON_PICKUP.getCode().equals(normalized)) {
            return PayTypeEnum.FULL.getCode();
        }
        if (!PayTypeEnum.FULL.getCode().equals(normalized)
            && !PayTypeEnum.INSTALLMENT.getCode().equals(normalized)) {
            throw new ServiceException("该支付方式暂不支持");
        }
        return normalized;
    }

    private List<String> invoiceValues(PurchaseOrderCreateBo bo) {
        List<String> values = new ArrayList<>();
        for (String value : List.of(StringUtils.blankToDefault(bo.getInvoiceRfc(), ""),
            StringUtils.blankToDefault(bo.getInvoiceName(), ""),
            StringUtils.blankToDefault(bo.getInvoiceTaxRegime(), ""),
            StringUtils.blankToDefault(bo.getInvoicePostalCode(), ""))) {
            if (StringUtils.isNotBlank(value)) {
                values.add(value);
            }
        }
        return values;
    }

    private String payloadHash(MallPurchaseProcess process, PurchaseOrderCreateBo bo, String payType) {
        StringBuilder text = new StringBuilder(String.valueOf(process.getProcessId())).append('|').append(payType).append('|')
            .append(bo.getVehicleVin()).append('|')
            .append(bo.getDownPayment()).append('|').append(bo.getInstallmentTerm()).append('|')
            .append(bo.getContactName()).append('|').append(bo.getContactPhone()).append('|')
            .append(DigestUtil.sha256Hex(StringUtils.blankToDefault(bo.getDocumentType(), "") + "|"
                + StringUtils.blankToDefault(bo.getDocumentNumber(), "")));
        for (AppOrderCreateBo.Item item : bo.getItems() == null ? List.<AppOrderCreateBo.Item>of() : bo.getItems()) {
            text.append('|').append(item == null ? null : item.getGoodsId())
                .append(':').append(item == null ? null : item.getQuantity());
        }
        return DigestUtil.sha256Hex(text.toString());
    }

    private String nextPickupCode() {
        for (int i = 0; i < 8; i++) {
            String code = String.format("%06d", Math.floorMod(IdWorker.getId(), 1_000_000L));
            if (orderMapper.lambda().eq(MallOrder::getPickupCode, code).count() == 0) {
                return code;
            }
        }
        throw new ServiceException("取货码生成失败，请重试");
    }

    private void event(MallPurchaseProcess process, StoreSession session, String requestId,
                       MallOrder order, String eventType) {
        MallPurchaseProcessEvent event = new MallPurchaseProcessEvent();
        event.setEventId(IdWorker.getId());
        event.setProcessId(process.getProcessId());
        event.setEventKey("ORDER:" + requestId);
        event.setEventType(eventType);
        event.setFromStage(PurchaseStageEnum.AT_STORE.getCode());
        event.setToStage(PurchaseStageEnum.IN_TRADE.getCode());
        event.setFromStatus(PurchaseLifecycleStatusEnum.ACTIVE.getCode());
        event.setToStatus(PurchaseLifecycleStatusEnum.ACTIVE.getCode());
        event.setActorType("EMPLOYEE");
        event.setActorId(session.employeeId());
        event.setEvidenceType("ORDER");
        event.setEvidenceId(order.getOrderNo());
        event.setOccurredAt(MallTime.now());
        event.setCreateTime(MallTime.now());
        eventMapper.insert(event);
    }

    private PurchaseOrderVo toVo(MallOrder order, String processNo) {
        if (order == null) {
            throw new ServiceException("订单不存在");
        }
        PurchaseOrderVo vo = new PurchaseOrderVo();
        vo.setOrderId(order.getOrderId());
        vo.setOrderNo(order.getOrderNo());
        vo.setProcessNo(processNo);
        vo.setPurchaseProcessId(order.getPurchaseProcessId());
        vo.setCustomerUserId(order.getUserId());
        vo.setStoreId(order.getStoreId());
        vo.setEmployeeId(order.getEmployeeId());
        vo.setPayType(order.getPayType());
        vo.setStatus(order.getStatus());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setDownPayment(order.getDownPayment());
        vo.setInstallmentAmount(order.getInstallmentAmount());
        vo.setInstallmentTerm(order.getInstallmentTerm());
        vo.setCreditApplyNo(order.getCreditApplyNo());
        return vo;
    }
}
