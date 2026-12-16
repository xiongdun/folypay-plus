package com.folypay.credit.liteflow.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import lombok.RequiredArgsConstructor;

import java.util.Map;

/**
 * 风控决策(按授信/用信场景调用风控服务)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@LiteflowComponent("risk")
public class RiskComponent extends NodeComponent {

    private final RiskService riskService;

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        RiskResult result;
        if ("CREDIT".equals(context.getBizType())) {
            result = riskService.creditDecision(context.getCreditApply());
        } else if ("LOAN".equals(context.getBizType())) {
            result = riskService.loanDecision(context.getLoanApply());
        } else {
            throw new ServiceException("风控节点不支持的业务类型: " + context.getBizType());
        }
        mapToContext(context, result);
    }

    private void mapToContext(CreditFlowContext context, RiskResult result) {
        context.setResult(result);
        Map<String, Object> variables = context.getVariables();
        variables.put("decisionId", result.getDecisionId());
        variables.put("requestId", result.getRequestId());
        variables.put("processStatus", result.getProcessStatus());
        variables.put("riskResult", result.getRiskResult());
        variables.put("finalFlag", result.getFinalFlag());
        variables.put("riskScore", result.getScore());
        variables.put("fraudScore", result.getFraudScore());
        variables.put("grade", result.getGrade());
        variables.put("reasons", result.getReasons());
        variables.put("suggestAmount", result.getSuggestAmount());
        variables.put("rate", result.getRate());
        variables.put("versions", result.getVersions());
        variables.put("degrade", result.getDegrade());
        variables.put("cost", result.getCost());
    }

}
