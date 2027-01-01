package com.folypay.credit.admin.service;

import com.folypay.credit.admin.domain.vo.CreditRemoteSummaryVo;
import com.folypay.mall.api.RemoteMallService;
import com.folypay.mall.api.domain.RemoteInstallmentOrderSummaryVo;
import com.folypay.risk.api.RemoteRiskService;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.common.constants.CommonConstants;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.dubbo.rpc.RpcContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 管理端跨服务只读摘要：短超时、零重试，任何远程异常转换为局部 UNAVAILABLE，不伪造业务事实。
 */
@Slf4j
@Service
public class CreditRemoteSummaryService {

    @DubboReference(check = false, timeout = 1200, retries = 0)
    private RemoteRiskService remoteRiskService;

    @DubboReference(check = false, timeout = 1200, retries = 0)
    private RemoteMallService remoteMallService;

    @Value("${credit.remote-summary.timeout-ms:1200}")
    private long timeoutMs = 1200L;

    @PostConstruct
    void validateTimeoutConfig() {
        if (timeoutMs <= 0) {
            throw new IllegalStateException("credit.remote-summary.timeout-ms必须大于0");
        }
    }

    /**
     * 按原业务键查询风险摘要，只返回授权摘要字段，不返回敏感变量、完整模型输入或原始征信。
     */
    public CreditRemoteSummaryVo riskSummary(String sceneCode, String bizNo) {
        CreditRemoteSummaryVo result = envelope("risk");
        if (remoteRiskService == null) {
            return unavailable(result, "风险服务未装配");
        }
        try {
            RemoteRiskDecisionVo decision = invokeWithTimeout(() -> remoteRiskService.getDecision(sceneCode, bizNo));
            if (decision == null) {
                result.setStatus("NOT_FOUND");
                result.setMessage("未查询到风险决策摘要");
                return result;
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("decisionId", decision.getDecisionId());
            data.put("requestId", decision.getRequestId());
            data.put("processStatus", decision.getProcessStatus());
            data.put("riskResult", decision.getRiskResult());
            data.put("finalFlag", decision.getFinalFlag());
            data.put("riskScore", decision.getRiskScore());
            data.put("fraudScore", decision.getFraudScore());
            data.put("stageVerdicts", decision.getExtensions() == null ? null
                : decision.getExtensions().get("stageVerdicts"));
            data.put("riskGrade", decision.getRiskGrade());
            data.put("suggestAmount", decision.getSuggestAmount());
            data.put("suggestRate", decision.getSuggestRate());
            data.put("reasonCodes", decision.getReasonCodes());
            data.put("versions", decision.getVersions());
            data.put("degradeCode", decision.getDegradeCode());
            data.put("reviewStatus", decision.getReviewStatus());
            data.put("supplementItems", decision.getSupplementItems());
            data.put("supplementDeadline", decision.getSupplementDeadline());
            data.put("dueTime", decision.getDueTime());
            result.setStatus("AVAILABLE");
            result.setMessage("ok");
            result.setData(data);
        } catch (RuntimeException exception) {
            log.warn("风险摘要暂不可用, scene={}, bizNo={}", sceneCode, bizNo);
            unavailable(result, "风险摘要暂不可用");
        }
        return result;
    }

    /**
     * 按商城订单号读取最小分期摘要；不存在或远程不可用与成功严格区分。
     */
    public CreditRemoteSummaryVo mallSummary(String orderNo) {
        CreditRemoteSummaryVo result = envelope("mall");
        if (orderNo == null || orderNo.isBlank()) {
            result.setStatus("NOT_APPLICABLE");
            result.setMessage("非商城分期订单");
            return result;
        }
        if (remoteMallService == null) {
            return unavailable(result, "商城服务未装配");
        }
        try {
            RemoteInstallmentOrderSummaryVo order =
                invokeWithTimeout(() -> remoteMallService.getInstallmentOrderSummary(orderNo));
            if (order == null) {
                result.setStatus("NOT_FOUND");
                result.setMessage("未查询到关联商城订单摘要");
                return result;
            }
            result.setStatus("AVAILABLE");
            result.setMessage("ok");
            result.setData(order);
        } catch (RuntimeException exception) {
            log.warn("商城订单摘要暂不可用, orderNo={}", orderNo);
            unavailable(result, "商城订单摘要暂不可用");
        }
        return result;
    }

    private <T> T invokeWithTimeout(java.util.function.Supplier<T> invocation) {
        RpcContext.getClientAttachment().setAttachment(CommonConstants.TIMEOUT_KEY, String.valueOf(timeoutMs));
        try {
            return invocation.get();
        } finally {
            RpcContext.getClientAttachment().removeAttachment(CommonConstants.TIMEOUT_KEY);
        }
    }

    private CreditRemoteSummaryVo envelope(String source) {
        CreditRemoteSummaryVo vo = new CreditRemoteSummaryVo();
        vo.setSource(source);
        vo.setQueryTime(LocalDateTime.now());
        return vo;
    }

    private CreditRemoteSummaryVo unavailable(CreditRemoteSummaryVo vo, String message) {
        vo.setStatus("UNAVAILABLE");
        vo.setMessage(message);
        vo.setData(null);
        return vo;
    }
}
