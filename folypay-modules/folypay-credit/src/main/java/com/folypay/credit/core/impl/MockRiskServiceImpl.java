package com.folypay.credit.core.impl;

import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.LoanApply;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * 风控决策本地模拟实现
 * 仅在非生产环境显式配置 risk.client.mode=mock 时启用
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Service
@Profile("!prod & !production")
@ConditionalOnProperty(prefix = "risk.client", name = "mode", havingValue = "mock")
public class MockRiskServiceImpl implements RiskService {

    /**
     * credit decision
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RiskResult creditDecision(CreditApply apply) {
        RiskResult result = RiskResult.pass(650);
        result.setRequestId(apply.getApplyNo());
        result.setDecisionId(apply.getApplyId());
        return result;
    }

    /**
     * loan decision
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RiskResult loanDecision(LoanApply apply) {
        RiskResult result = RiskResult.pass(660);
        result.setRequestId(apply.getApplyNo());
        result.setDecisionId(apply.getLoanApplyId());
        return result;
    }

    @Override
    public RiskResult evaluate(RemoteRiskDecisionBo request) {
        RiskResult result = RiskResult.pass(650);
        result.setRequestId(request.getRequestId());
        result.setDecisionId(request.getBizId());
        return result;
    }

    @Override
    public RiskResult getDecision(String sceneCode, String requestId) {
        RiskResult result = RiskResult.pass(650);
        result.setRequestId(requestId);
        return result;
    }

    @Override
    public List<RemoteRiskEventReceipt> ingestEventBatch(List<RemoteRiskEventBo> events) {
        if (events == null) {
            return List.of();
        }
        return events.stream().map(event -> {
            RemoteRiskEventReceipt receipt = new RemoteRiskEventReceipt();
            receipt.setEventId(event.getEventId());
            receipt.setStatus("ACCEPTED");
            receipt.setDuplicated(false);
            receipt.setMessage("mock接收成功");
            return receipt;
        }).toList();
    }

}
