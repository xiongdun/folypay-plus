package com.folypay.risk.core.model;

import com.folypay.risk.domain.RiskDecisionModel;

/** 模型真实调用失败原因，并携带已保存的独立失败证据。 */
public class ModelInvocationException extends RuntimeException {

    private final RiskDecisionModel evidence;

    public ModelInvocationException(String message, Throwable cause, RiskDecisionModel evidence) {
        super(message, cause);
        this.evidence = evidence;
    }

    public RiskDecisionModel getEvidence() {
        return evidence;
    }
}
