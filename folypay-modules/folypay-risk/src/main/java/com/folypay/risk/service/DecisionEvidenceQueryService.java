package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.evidence.DecisionArchiveRepository;
import com.folypay.risk.core.evidence.DecisionEvidenceAssembler;
import com.folypay.risk.core.evidence.DecisionEvidence;
import com.folypay.risk.core.evidence.DecisionEvidenceRepository;
import com.folypay.risk.domain.vo.RiskDecisionDetailVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 在线与归档决策的统一证据聚合查询。
 */
@Service
@RequiredArgsConstructor
public class DecisionEvidenceQueryService {

    private final DecisionEvidenceRepository evidenceRepository;
    private final DecisionArchiveRepository archiveRepository;
    private final DecisionEvidenceAssembler evidenceAssembler;

    /** 查询在线完整证据。 */
    public RiskDecisionDetailVo getOnlineDetail(Long decisionId) {
        DecisionEvidence evidence = evidenceRepository.findOnline(decisionId);
        if (evidence == null) {
            throw new ServiceException("在线决策证据不存在或已归档: " + decisionId);
        }
        return evidenceAssembler.toDetail(evidence);
    }

    /** 查询归档完整证据，字段结构与在线查询一致。 */
    public RiskDecisionDetailVo getArchivedDetail(Long decisionId) {
        DecisionEvidence evidence = archiveRepository.findEvidence(decisionId);
        if (evidence == null) {
            throw new ServiceException("归档决策证据不存在: " + decisionId);
        }
        return evidenceAssembler.toDetail(evidence);
    }

    /** 回放优先读取在线证据，已归档时读取同一结构的归档快照。 */
    public DecisionEvidence getReplayEvidence(Long decisionId) {
        DecisionEvidence evidence = evidenceRepository.findOnline(decisionId);
        return evidence != null ? evidence : archiveRepository.findEvidence(decisionId);
    }
}
