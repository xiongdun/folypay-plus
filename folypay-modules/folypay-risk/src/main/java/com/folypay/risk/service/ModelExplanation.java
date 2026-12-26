package com.folypay.risk.service;

import java.util.List;

/** 单笔决策全部模型调用的可解释输出，多个模型保持独立证据。 */
public record ModelExplanation(
    Long decisionId,
    List<ModelEvidenceExplanation> models
) {
    public ModelExplanation {
        models = models == null ? List.of() : List.copyOf(models);
    }
}
