package com.folypay.credit.liteflow.disburse;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.PaymentService;
import com.folypay.credit.liteflow.CreditFlowContext;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;

/**
 * 旧支付节点兼容实现，仅随非生产 Mock 支付显式启用；统一支付主链不再编排该节点。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("payment")
@Profile("!prod & !production")
@ConditionalOnProperty(prefix = "credit.payment.mock", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class PaymentComponent extends NodeComponent {

    private final PaymentService paymentService;

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if ("DISBURSE".equals(context.getBizType()) && context.getLoanContract() != null) {
            String transNo = paymentService.disburse(context.getLoanContract().getDisburseClabe(),
                context.getLoanContract().getPrincipal(), context.getLoanContract().getBillNo());
            context.getLoanContract().setDisburseTransNo(transNo);
            context.getVariables().put("disburseTransNo", transNo);
            return;
        }
        if ("REPAY_DEDUCT".equals(context.getBizType()) && context.getRepayApply() != null) {
            String transNo = paymentService.deduct(context.getRepayApply().getClabe(),
                context.getRepayApply().getRepayAmount(), context.getRepayApply().getApplyNo());
            context.getRepayApply().setPaymentTransNo(transNo);
            context.getVariables().put("paymentTransNo", transNo);
            return;
        }
        throw new ServiceException("支付节点缺少有效的放款或还款上下文");
    }

}
