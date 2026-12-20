package com.folypay.credit.liteflow.repay;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.core.WriteOffResult;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.liteflow.CreditFlowContext;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;

/**
 * 循环额度释放(恢复可用额度并记流水)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("lineRelease")
@RequiredArgsConstructor
public class LineReleaseComponent extends NodeComponent {

    private final ICreditLineService lineService;

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        if (context.getLoanContract() != null && context.getResult() instanceof WriteOffResult result
            && result.getPrincipal() != null && result.getPrincipal().compareTo(BigDecimal.ZERO) > 0) {
            lineService.release(context.getLoanContract().getLineId(), result.getPrincipal(),
                "还款释放", "REPAY", context.getRepayApply().getApplyNo());
            context.getVariables().put("lineReleased", true);
        }
    }

}
