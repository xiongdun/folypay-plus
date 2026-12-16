package com.folypay.risk.core.evidence;

import com.folypay.risk.domain.RiskDecision;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 在线决策证据读取及归档状态迁移端口。
 */
public interface DecisionEvidenceRepository {

    /** 查询仍在线的完整证据，不存在或已归档时返回 null。 */
    DecisionEvidence findOnline(Long decisionId);

    /** 查询超过在线留存期且已有最终结论的决策。 */
    List<RiskDecision> findArchiveCandidates(LocalDateTime now, LocalDateTime onlineCutoff, int limit);

    /** 仅修改归档元数据，不允许覆盖最终业务结论。 */
    boolean markArchived(Long decisionId, LocalDateTime archiveTime, String archiveUri, LocalDateTime retentionUntil);
}
