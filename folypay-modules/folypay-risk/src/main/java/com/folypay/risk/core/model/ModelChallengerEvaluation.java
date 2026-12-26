package com.folypay.risk.core.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 模型挑战者成熟表现比较与晋级门禁判定结果。 */
public record ModelChallengerEvaluation(
    Long experimentId,
    boolean passed,
    List<String> reasons,
    ModelChallengerArmMetrics champion,
    ModelChallengerArmMetrics challenger,
    Map<String, BigDecimal> metrics
) {
    public ModelChallengerEvaluation {
        reasons = reasons == null ? List.of() : List.copyOf(reasons);
        metrics = metrics == null ? Map.of() : Map.copyOf(metrics);
    }
}
