package com.folypay.mall.dubbo;

import com.folypay.mall.api.RemoteMallService;
import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;
import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentFileOwnershipVo;
import com.folypay.mall.api.domain.RemoteInstallmentOrderSummaryVo;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.integration.foal.service.FoalOutboxService;
import com.folypay.mall.mapper.MallOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 商城服务远程接口实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Service
@DubboService
@RequiredArgsConstructor
public class RemoteMallServiceImpl implements RemoteMallService {

    private final MallOrderMapper orderMapper;
    private final com.folypay.mall.service.IMallOrderService orderService;

    @Autowired(required = false)
    private FoalOutboxService foalOutboxService;

    /**
     * ping
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String ping() {
        return "folypay-mall 商城服务 Dubbo 连通正常";
    }

    /**
     * 授信结果回写: 待授信 -> 已授信/已拒绝(状态只前进, 幂等)
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void notifyCreditResult(RemoteInstallmentCreditResultBo result) {
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, result.getOrderNo()).one();
        if (order == null) {
            log.warn("授信结果回写未找到订单,orderNo={}", result.getOrderNo());
            return;
        }
        if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            log.warn("已取消订单收到迟到授信结果,保持取消状态,orderNo={},result={}", result.getOrderNo(), result.getResult());
            return;
        }
        if (!OrderStatusEnum.PENDING_CREDIT.getCode().equals(order.getStatus())) {
            return;
        }
        if ("APPROVED".equals(result.getResult())) {
            boolean updated = orderMapper.lambdaUpdate()
                .set(MallOrder::getStatus, OrderStatusEnum.CREDIT_APPROVED.getCode())
                .set(MallOrder::getCreditApplyNo, result.getApplyNo())
                .set(MallOrder::getCreditContractNo, result.getCreditContractNo())
                .eq(MallOrder::getOrderId, order.getOrderId())
                .eq(MallOrder::getStatus, OrderStatusEnum.PENDING_CREDIT.getCode())
                .update();
            if (updated && "FOAL".equals(order.getSource()) && foalOutboxService != null) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("orderNo", order.getOrderNo());
                payload.put("applyNo", result.getApplyNo());
                payload.put("creditContractNo", result.getCreditContractNo());
                payload.put("status", "SIGNED");
                foalOutboxService.enqueueContractSigned(order.getOrderNo(),
                    StringUtils.blankToDefault(result.getCreditContractNo(), result.getApplyNo()), payload);
            }
        } else {
            orderMapper.lambdaUpdate()
                .set(MallOrder::getStatus, OrderStatusEnum.CREDIT_REJECTED.getCode())
                .set(MallOrder::getCreditApplyNo, result.getApplyNo())
                .set(MallOrder::getCancelReason, result.getRejectReason())
                .eq(MallOrder::getOrderId, order.getOrderId())
                .eq(MallOrder::getStatus, OrderStatusEnum.PENDING_CREDIT.getCode())
                .update();
        }
    }

    /**
     * 用信/放款结果统一进入订单状态机，支持处理中、拒绝、重复和迟到结果。
     */
    @Override
    public void notifyLoanResult(RemoteInstallmentLoanResultBo result) {
        orderService.applyLoanResult(result.getOrderNo(), result.getLoanRequestId(), result.getResult(),
            result.getBillNo(), result.getMessage());
    }

    /** 借据结清只推进对应还款中订单，重复或乱序通知保持幂等。 */
    @Override
    public void notifyLoanSettled(RemoteInstallmentLoanSettledBo result) {
        orderService.applyLoanSettled(result);
    }

    /** 首付状态独立回写，不混同授信或交付状态。 */
    @Override
    public void notifyDownPaymentResult(RemoteInstallmentDownPaymentResultBo result) {
        orderService.applyDownPaymentResult(result);
    }

    /**
     * 信贷管理端只读订单摘要；该方法不修改订单状态。
     */
    @Override
    public RemoteInstallmentOrderSummaryVo getInstallmentOrderSummary(String orderNo) {
        if (StringUtils.isBlank(orderNo)) {
            return null;
        }
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null) {
            return null;
        }
        RemoteInstallmentOrderSummaryVo vo = new RemoteInstallmentOrderSummaryVo();
        BeanUtils.copyProperties(order, vo);
        return vo;
    }

    /** 只允许已认领且未取消的分期订单上传客户影像，不返回联系方式等敏感字段。 */
    @Override
    public RemoteInstallmentFileOwnershipVo getInstallmentFileOwnership(String orderNo) {
        return ownership(orderNo, false);
    }

    /** 门店车辆交付影像同时服务分期与全款订单，仅返回归属所需标识。 */
    @Override
    public RemoteInstallmentFileOwnershipVo getStoreEvidenceFileOwnership(String orderNo) {
        return ownership(orderNo, true);
    }

    private RemoteInstallmentFileOwnershipVo ownership(String orderNo, boolean includeFullPayment) {
        if (StringUtils.isBlank(orderNo)) {
            return null;
        }
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || order.getUserId() == null
            || OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            return null;
        }
        boolean payTypeAllowed = PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            || (includeFullPayment && PayTypeEnum.FULL.getCode().equals(order.getPayType()));
        if (!payTypeAllowed) {
            return null;
        }
        RemoteInstallmentFileOwnershipVo vo = new RemoteInstallmentFileOwnershipVo();
        vo.setMallOrderNo(order.getOrderNo());
        vo.setCustomerUserId(order.getUserId());
        return vo;
    }

}
