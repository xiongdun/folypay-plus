package com.folypay.risk.core.model;

import com.folypay.risk.domain.RiskDecisionModel;

/** 单次模型执行结果及已持久化的独立调用证据。 */
public record ModelInvocationResult(
    ModelExecutionResult executionResult,
    RiskDecisionModel evidence
) {
}
