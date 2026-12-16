package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.config.properties.RiskEvidenceProperties;
import com.folypay.risk.core.evidence.DecisionArchiveCodec;
import com.folypay.risk.core.evidence.DecisionArchiveRepository;
import com.folypay.risk.core.evidence.DecisionEvidence;
import com.folypay.risk.core.evidence.DecisionEvidenceRepository;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionArchive;
import com.folypay.risk.enums.FinalFlag;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/**
 * 可配置在线留存和完整证据归档任务实现。
 */
@Service
@RequiredArgsConstructor
public class DecisionArchiveService {

    private final DecisionEvidenceRepository evidenceRepository;
    private final DecisionArchiveRepository archiveRepository;
    private final DecisionArchiveCodec archiveCodec;
    private final RiskEvidenceProperties properties;

    /**
     * 归档超过在线留存期的最终决策；归档记录和主记录归档元数据在同一事务提交。
     *
     * @return 本次成功归档的决策数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int archiveExpired(LocalDateTime now) {
        LocalDateTime onlineCutoff = now.minusDays(properties.getOnlineDays());
        List<RiskDecision> candidates = evidenceRepository.findArchiveCandidates(now, onlineCutoff,
            properties.getArchiveBatchSize());
        int archived = 0;
        for (RiskDecision candidate : candidates) {
            DecisionEvidence evidence = evidenceRepository.findOnline(candidate.getDecisionId());
            if (evidence == null) {
                continue;
            }
            archive(evidence, now);
            archived++;
        }
        return archived;
    }

    private void archive(DecisionEvidence evidence, LocalDateTime now) {
        RiskDecision decision = evidence.decision();
        LocalDateTime decisionTime = decision.getDecisionTime() == null ? now : decision.getDecisionTime();
        LocalDateTime retentionUntil = decisionTime.plusDays(properties.getRetentionDays());
        String archiveUri = "db://risk_decision_archive/" + decision.getDecisionId();
        decision.setArchiveStatus("ARCHIVED");
        decision.setArchiveTime(now);
        decision.setArchiveUri(archiveUri);
        decision.setRetentionUntil(retentionUntil);
        DecisionArchiveCodec.EncodedArchive encoded = archiveCodec.encode(evidence);
        RiskDecisionArchive archive = new RiskDecisionArchive();
        archive.setDecisionId(decision.getDecisionId());
        archive.setSceneCode(decision.getSceneCode());
        archive.setRequestId(decision.getRequestId());
        archive.setArchiveMonth(YearMonth.from(decisionTime).toString());
        archive.setOriginalDecisionTime(decisionTime);
        archive.setArchivePayload(encoded.ciphertext());
        archive.setPayloadHash(encoded.plaintextHash());
        archive.setEncryptionFlag(FinalFlag.Y.getCode());
        archive.setSensitiveLevel(decision.getSensitiveLevel());
        archive.setArchiveTime(now);
        archive.setRetentionUntil(retentionUntil);
        archiveRepository.save(archive);
        if (!evidenceRepository.markArchived(decision.getDecisionId(), now, archiveUri, retentionUntil)) {
            throw new ServiceException("决策归档状态迁移冲突: " + decision.getDecisionId());
        }
    }
}
