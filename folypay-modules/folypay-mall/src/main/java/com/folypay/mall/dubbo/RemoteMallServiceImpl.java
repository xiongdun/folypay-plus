package com.folypay.mall.dubbo;

import com.folypay.mall.api.RemoteMallService;
import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.stereotype.Service;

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
    public void notifyCreditResult(RemoteInstallmentCreditResultBo result) {
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, result.getOrderNo()).one();
        if (order == null) {
            log.warn("授信结果回写未找到订单,orderNo={}", result.getOrderNo());
            return;
        }
        if (!OrderStatusEnum.PENDING_CREDIT.getCode().equals(order.getStatus())) {
            return;
        }
        if ("APPROVED".equals(result.getResult())) {
            orderMapper.lambdaUpdate()
                .set(MallOrder::getStatus, OrderStatusEnum.CREDIT_APPROVED.getCode())
                .set(MallOrder::getCreditApplyNo, result.getApplyNo())
                .set(MallOrder::getCreditContractNo, result.getCreditContractNo())
                .eq(MallOrder::getOrderId, order.getOrderId())
                .eq(MallOrder::getStatus, OrderStatusEnum.PENDING_CREDIT.getCode())
                .update();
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
     * 用信(放款)结果回写: 已授信 -> 还款中(状态只前进, 幂等)
     */
    @Override
    public void notifyLoanResult(RemoteInstallmentLoanResultBo result) {
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, result.getOrderNo()).one();
        if (order == null) {
            log.warn("用信结果回写未找到订单,orderNo={}", result.getOrderNo());
            return;
        }
        if ("SUCCESS".equals(result.getResult())
            && OrderStatusEnum.CREDIT_APPROVED.getCode().equals(order.getStatus())) {
            orderMapper.lambdaUpdate()
                .set(MallOrder::getStatus, OrderStatusEnum.REPAYING.getCode())
                .set(MallOrder::getBillNo, result.getBillNo())
                .eq(MallOrder::getOrderId, order.getOrderId())
                .eq(MallOrder::getStatus, OrderStatusEnum.CREDIT_APPROVED.getCode())
                .update();
        }
    }

}
