package com.folypay.credit.core.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.LoanApply;
import com.folypay.risk.api.RemoteRiskService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import com.folypay.risk.api.domain.RemoteRiskSupplementResultVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementSubmitBo;

import java.util.List;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 基于 Dubbo 的风控决策实现。
 * 远程异常直接向上抛出，不降级为本地模拟通过。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Service
@ConditionalOnProperty(prefix = "risk.client", name = "mode", havingValue = "dubbo", matchIfMissing = true)
public class DubboRiskServiceImpl implements RiskService {

    @DubboReference(timeout = 5000, retries = 0)
    private RemoteRiskService remoteRiskService;

    @Override
    public RiskResult creditDecision(CreditApply apply) {
        return evaluate(RiskDecisionRequestFactory.creditRequest(apply));
    }

    @Override
    public RiskResult loanDecision(LoanApply apply) {
        return evaluate(RiskDecisionRequestFactory.loanRequest(apply));
    }

    @Override
    public RiskResult evaluate(RemoteRiskDecisionBo request) {
        RemoteRiskDecisionVo response = remoteRiskService.evaluate(request);
        if (response == null) {
            throw new ServiceException("风控服务未返回决策结果");
        }
        return mapResponse(response);
    }

    @Override
    public RiskResult getDecision(String sceneCode, String requestId) {
        RemoteRiskDecisionVo response = remoteRiskService.getDecision(sceneCode, requestId);
        return response == null ? null : mapResponse(response);
    }

    @Override
    public List<RemoteRiskEventReceipt> ingestEventBatch(List<RemoteRiskEventBo> events) {
        if (events == null || events.isEmpty()) {
            return List.of();
        }
        List<RemoteRiskEventReceipt> receipts = remoteRiskService.ingestEventBatch(events);
        if (receipts == null || receipts.size() != events.size()) {
            throw new ServiceException("风控事件回执数量与请求不一致");
        }
        return receipts;
    }

    @Override
    public RemoteRiskSupplementResultVo submitSupplement(RemoteRiskSupplementSubmitBo request) {
        return remoteRiskService.submitSupplement(request);
    }

    @Override
    public RemoteRiskSupplementResultVo getSupplement(String sceneCode, Long decisionId, Long customerId,
                                                      String requestId) {
        return remoteRiskService.getSupplement(sceneCode, decisionId, customerId, requestId);
    }

    private RiskResult mapResponse(RemoteRiskDecisionVo response) {
        RiskResult result = new RiskResult();
        result.setDecisionId(response.getDecisionId());
        result.setRequestId(response.getRequestId());
        result.setProcessStatus(response.getProcessStatus());
        result.setRiskResult(response.getRiskResult());
        result.setFinalFlag(Boolean.TRUE.equals(response.getFinalFlag()));
        result.setScore(response.getRiskScore());
        result.setFraudScore(response.getFraudScore());
        result.setGrade(response.getRiskGrade());
        result.setReasons(response.getReasonCodes());
        result.setSuggestAmount(response.getSuggestAmount());
        result.setRate(response.getSuggestRate());
        result.setVersions(response.getVersions());
        result.setDegrade(response.getDegradeCode());
        result.setCost(response.getTotalCostMs());
        result.setSupplementItems(response.getSupplementItems());
        result.setSupplementDeadline(response.getSupplementDeadline());
        result.setDueTime(response.getDueTime());
        result.setReviewStatus(response.getReviewStatus());
        result.setDispositions(response.getDispositions() == null ? new java.util.ArrayList<>()
            : new java.util.ArrayList<>(response.getDispositions()));
        result.setSuggestion(response.getSuggestion());
        result.setExtensions(response.getExtensions() == null ? new java.util.LinkedHashMap<>()
            : new java.util.LinkedHashMap<>(response.getExtensions()));
        return result;
    }

}
