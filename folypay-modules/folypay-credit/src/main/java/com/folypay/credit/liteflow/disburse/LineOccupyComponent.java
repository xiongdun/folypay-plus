package com.folypay.credit.liteflow.disburse;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.liteflow.CreditFlowContext;
import lombok.RequiredArgsConstructor;

/**
 * 额度占用并记录额度流水
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("lineOccupy")
@RequiredArgsConstructor
public class LineOccupyComponent extends NodeComponent {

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
        if (context.getLoanApply() == null) {
            throw new ServiceException("额度占用节点缺少用信申请");
        }
        lineService.occupy(context.getLoanApply().getLineId(), context.getLoanApply().getLoanAmount(),
            "用信放款", "LOAN", context.getLoanApply().getApplyNo());
        context.getVariables().put("lineOccupied", true);
    }

}
