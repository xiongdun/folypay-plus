package com.folypay.risk.core.evidence;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.mapper.HistoricalArtifactMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;

/**
 * 从不可变历史版本表读取制品，退役状态不会触发当前版本替换。
 */
@Component
@RequiredArgsConstructor
public class DatabaseHistoricalArtifactStore implements HistoricalArtifactStore {

    private final RiskStrategyVersionMapper strategyVersionMapper;
    private final HistoricalArtifactMapper artifactMapper;

    @Override
    public HistoricalStrategyArtifact loadStrategy(RiskDecision decision) {
        RiskStrategyVersion version = strategyVersionMapper.selectByVersion(decision.getStrategyId(),
            decision.getStrategyVersion());
        if (version == null || !Objects.equals(version.getArtifactHash(), decision.getRuleArtifactHash())) {
            throw new ServiceException("原策略版本或制品哈希不存在，禁止以当前策略替代");
        }
        if (version.getDefinitionJson() == null || version.getDefinitionJson().isBlank()) {
            throw new ServiceException("原策略制品内容不可用，禁止以当前策略替代");
        }
        if (!Objects.equals(version.getEngineVersion(), decision.getEngineVersion())) {
            throw new ServiceException("原策略制品引擎版本与决策证据不一致");
        }
        return new HistoricalStrategyArtifact(version.getDefinitionJson(), version.getEngineVersion());
    }

    @Override
    public HistoricalModelArtifact loadModel(RiskDecisionModel evidence) {
        Map<String, Object> row = artifactMapper.findModelArtifact(evidence.getModelVersionId(),
            evidence.getModelVersion(), evidence.getArtifactUri(), evidence.getArtifactHash());
        if (row == null || row.isEmpty()) {
            throw new ServiceException("原模型版本或制品哈希不存在，禁止以当前模型替代: " + evidence.getModelCode());
        }
        String content = text(row.get("artifactContent"));
        if (content == null || content.isBlank()) {
            throw new ServiceException("原模型制品内容不可用，禁止以当前模型替代: " + evidence.getModelCode());
        }
        String engineVersion = text(row.get("engineVersion"));
        if (!Objects.equals(engineVersion, evidence.getEngineVersion())) {
            throw new ServiceException("原模型制品引擎版本与调用证据不一致: " + evidence.getModelCode());
        }
        return new HistoricalModelArtifact(text(row.get("algorithmType")), text(row.get("variableSetId")),
            text(row.get("variableSetVersion")), content, engineVersion,
            "APPROVED".equals(text(row.get("approvalStatus"))));
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }
}
