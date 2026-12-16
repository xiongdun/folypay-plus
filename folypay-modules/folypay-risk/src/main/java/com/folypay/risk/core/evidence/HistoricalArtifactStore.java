package com.folypay.risk.core.evidence;

import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;

/**
 * 按原决策版本指针读取历史制品，禁止用当前冠军或当前发布版本替代。
 */
public interface HistoricalArtifactStore {

    /** 读取原策略版本及哈希对应的制品。 */
    HistoricalStrategyArtifact loadStrategy(RiskDecision decision);

    /** 读取原模型调用记录对应的制品。 */
    HistoricalModelArtifact loadModel(RiskDecisionModel modelEvidence);
}
