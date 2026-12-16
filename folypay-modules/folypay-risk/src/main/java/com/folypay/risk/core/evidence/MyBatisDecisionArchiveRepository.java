package com.folypay.risk.core.evidence;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskDecisionArchive;
import com.folypay.risk.mapper.RiskDecisionArchiveMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * 基于独立归档表的实现，不在线表明细上做逻辑删除或覆盖更新。
 */
@Repository
@RequiredArgsConstructor
public class MyBatisDecisionArchiveRepository implements DecisionArchiveRepository {

    private final RiskDecisionArchiveMapper archiveMapper;
    private final DecisionArchiveCodec archiveCodec;

    @Override
    public void save(RiskDecisionArchive archive) {
        if (archiveMapper.insert(archive) <= 0) {
            throw new ServiceException("决策归档证据保存失败");
        }
    }

    @Override
    public DecisionEvidence findEvidence(Long decisionId) {
        RiskDecisionArchive archive = archiveMapper.selectById(decisionId);
        return archive == null ? null : archiveCodec.decode(archive);
    }

    @Override
    public RiskDecisionArchive findRecord(Long decisionId) {
        return archiveMapper.selectById(decisionId);
    }
}
