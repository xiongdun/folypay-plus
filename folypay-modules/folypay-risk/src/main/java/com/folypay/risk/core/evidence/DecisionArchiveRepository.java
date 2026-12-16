package com.folypay.risk.core.evidence;

import com.folypay.risk.domain.RiskDecisionArchive;

/**
 * 决策归档存取端口。
 */
public interface DecisionArchiveRepository {

    /** 保存加密归档记录，主键或业务键重复时拒绝写入。 */
    void save(RiskDecisionArchive archive);

    /** 按决策编号读取并验证完整归档证据，不存在时返回 null。 */
    DecisionEvidence findEvidence(Long decisionId);

    /** 查询归档元数据，不存在时返回 null。 */
    RiskDecisionArchive findRecord(Long decisionId);
}
