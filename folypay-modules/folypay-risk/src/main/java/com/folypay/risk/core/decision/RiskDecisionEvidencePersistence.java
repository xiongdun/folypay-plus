package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.core.evidence.StoredEvidencePayload;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.enums.VariableSource;
import com.folypay.risk.mapper.RiskDecisionFeatureMapper;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskDecisionNodeMapper;
import com.folypay.risk.mapper.RiskDecisionPayloadMapper;
import com.folypay.risk.mapper.RiskDecisionRuleHitMapper;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import com.folypay.risk.service.IRiskReviewTaskService;
import com.folypay.risk.service.RiskOutboxDispatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 批量保存当前技术尝试的完整必要证据，任何写入失败均向上抛出并触发事务回滚。
 */
@Component
@RequiredArgsConstructor
public class RiskDecisionEvidencePersistence implements DecisionEvidencePersistence {

    private final RiskDecisionNodeMapper decisionNodeMapper;
    private final RiskDecisionPayloadMapper decisionPayloadMapper;
    private final RiskDecisionFeatureMapper decisionFeatureMapper;
    private final RiskDecisionRuleHitMapper decisionRuleHitMapper;
    private final RiskDecisionModelMapper decisionModelMapper;
    private final RiskOutboxEventMapper outboxEventMapper;
    private final RiskDecisionOutboxFactory outboxFactory;
    private final IRiskReviewTaskService reviewTaskService;
    private final JsonMapper jsonMapper;
    private final EvidencePayloadStorage payloadStorage;

    @Autowired(required = false)
    private RiskOutboxDispatchService outboxDispatchService;

    @Override
    public void persist(DecisionContext context) {
        RiskDecision decision = context.getDecision();
        if (context.getVersion() == null || context.getAssessment() == null) {
            throw new ServiceException("固定版本或风险裁决结果缺失，禁止保存最终证据");
        }
        LocalDateTime now = LocalDateTime.now();
        String snapshot = DecisionSnapshotCanonicalizer.toJson(jsonMapper, context.getVariables());
        StoredEvidencePayload storedSnapshot = payloadStorage.store(decision.getDecisionId(),
            decision.getAttemptNo(), "SNAPSHOT", snapshot);
        decision.setSnapshotHash(storedSnapshot.hash());
        decision.setSnapshotUri(storedSnapshot.uri());
        decision.setSensitiveLevel(sensitiveLevel(decision));
        PersistedNodes persistedNodes = persistNodes(context, now);
        persistRequestPayload(context);
        persistFeatures(context, now);
        persistRuleHits(context, persistedNodes, now);
        persistModelResults(context, persistedNodes, now);
        if (RiskResult.MANUAL.getCode().equals(decision.getRiskResult())
            || RiskResult.SUPPLEMENT.getCode().equals(decision.getRiskResult())) {
            reviewTaskService.ensureTask(decision);
        }
        persistOutbox(decision);
        context.setEvidencePersisted(true);
    }

    private PersistedNodes persistNodes(DecisionContext context, LocalDateTime now) {
        RiskDecision decision = context.getDecision();
        List<String> steps = List.copyOf(context.getExecutedSteps());
        List<RiskDecisionNode> nodes = new ArrayList<>(steps.size() + context.getStrategyNodes().size());
        for (int index = 0; index < steps.size(); index++) {
            String nodeId = steps.get(index);
            RiskDecisionNode node = new RiskDecisionNode();
            node.setDecisionId(decision.getDecisionId());
            node.setAttemptNo(decision.getAttemptNo());
            node.setNodeSeq(index + 1);
            node.setNodeId(nodeId);
            node.setNodeName(nodeId);
            node.setNodeType("TECHNICAL");
            node.setStrategyVersion(decision.getStrategyVersion());
            node.setRuleArtifactHash(decision.getRuleArtifactHash());
            node.setExecutionMode("ONLINE");
            node.setNodeStatus("SUCCESS");
            DecisionContext.StageTiming timing = context.stageTiming(nodeId);
            node.setStartTime(timing == null ? now : timing.startTime());
            node.setEndTime(timing == null ? now : timing.endTime());
            node.setCostTime(timing == null ? 0L : timing.costTimeMs());
            nodes.add(node);
        }
        int sequence = nodes.size();
        for (RiskDecisionNode node : context.getStrategyNodes()) {
            node.setDecisionId(decision.getDecisionId());
            node.setAttemptNo(decision.getAttemptNo());
            node.setNodeSeq(++sequence);
            if (node.getStrategyVersion() == null) {
                node.setStrategyVersion(decision.getStrategyVersion());
            }
            if (node.getRuleArtifactHash() == null) {
                node.setRuleArtifactHash(decision.getRuleArtifactHash());
            }
            if (node.getNodeStatus() == null) {
                node.setNodeStatus("SUCCESS");
            }
            if (node.getStartTime() == null) {
                node.setStartTime(now);
            }
            if (node.getEndTime() == null) {
                node.setEndTime(now);
            }
            if (node.getCostTime() == null) {
                node.setCostTime(0L);
            }
            nodes.add(node);
        }
        requireInserted(decisionNodeMapper.insertBatch(nodes), "决策节点证据保存失败");
        Long strategyNodeId = null;
        Map<String, Long> businessNodeIds = new java.util.HashMap<>();
        for (RiskDecisionNode node : nodes) {
            if (node.getNodeRecordId() == null) {
                throw new ServiceException("决策节点证据未生成主键");
            }
            if ("strategyExecute".equals(node.getNodeId())) {
                strategyNodeId = node.getNodeRecordId();
            }
            if (!"TECHNICAL".equals(node.getNodeType())) {
                businessNodeIds.put(node.getNodeId(), node.getNodeRecordId());
            }
        }
        return new PersistedNodes(strategyNodeId, businessNodeIds);
    }

    private record PersistedNodes(Long strategyNodeId, Map<String, Long> businessNodeIds) {
    }

    private void persistRequestPayload(DecisionContext context) {
        RiskDecision decision = context.getDecision();
        String payload = jsonMapper.writeValueAsString(context.getRequest());
        StoredEvidencePayload stored = payloadStorage.store(decision.getDecisionId(),
            decision.getAttemptNo(), "REQUEST", payload);
        RiskDecisionPayload entity = new RiskDecisionPayload();
        entity.setDecisionId(decision.getDecisionId());
        entity.setAttemptNo(decision.getAttemptNo());
        entity.setPayloadType("REQUEST");
        entity.setSchemaVersion("1.0");
        entity.setPayloadFormat("JSON");
        entity.setPayloadSummary(stored.summary());
        entity.setStorageType(stored.storageType());
        entity.setPayloadUri(stored.uri());
        entity.setPayloadHash(stored.hash());
        entity.setEncryptionFlag(stored.encryptionFlag());
        entity.setSensitiveLevel(sensitiveLevel(decision));
        requireInserted(decisionPayloadMapper.insert(entity) > 0, "决策请求证据保存失败");
    }

    private void persistFeatures(DecisionContext context, LocalDateTime now) {
        RiskDecision decision = context.getDecision();
        List<RiskDecisionFeature> features = new ArrayList<>(context.getVariables().size());
        context.getVariables().forEach((code, value) -> features.add(feature(context, code, value, now)));
        if (features.isEmpty()) {
            throw new ServiceException("必要变量快照为空，禁止保存最终证据");
        }
        requireInserted(decisionFeatureMapper.insertBatch(features), "决策变量证据保存失败");
    }

    private RiskDecisionFeature feature(DecisionContext context, String code, Object value, LocalDateTime now) {
        RiskDecision decision = context.getDecision();
        RiskDecisionFeature feature = new RiskDecisionFeature();
        feature.setDecisionId(decision.getDecisionId());
        feature.setAttemptNo(decision.getAttemptNo());
        feature.setVariableCode(code);
        feature.setVariableVersion("CONTEXT-1");
        feature.setVariableSetId(decision.getVariableSetId());
        feature.setVariableSetVersion(decision.getVariableSetVersion());
        feature.setSourceType(VariableSource.CONTEXT.getCode());
        feature.setSourceCode("REQUEST_SNAPSHOT");
        feature.setEventTime(decision.getDecisionTime());
        feature.setAvailableTime(decision.getRequestTime());
        feature.setCalculateTime(now);
        feature.setOfflineDataVersion(decision.getOfflineDataVersion());
        feature.setRequiredFlag(FinalFlag.Y.getCode());
        feature.setSensitiveLevel(sensitiveLevel(decision));
        feature.setEncryptionFlag(FinalFlag.N.getCode());
        feature.setMissingReason(value == null ? "NOT_COLLECTED" : "NONE");
        feature.setQualityStatus(value == null ? "MISSING" : qualityStatus(value));
        setFeatureValue(feature, value);
        com.folypay.risk.core.variable.ResolvedVariable resolved = context.getResolvedVariables().get(code);
        if (resolved != null) {
            feature.setVariableVersion(resolved.calculationVersion());
            feature.setDataType(resolved.dataType());
            feature.setSourceType(resolved.source().getCode());
            feature.setSourceCode(resolved.sourceCode());
            feature.setEventTime(localDateTime(resolved.eventTime(), decision.getDecisionTime()));
            feature.setAvailableTime(localDateTime(resolved.availableTime(), decision.getRequestTime()));
            feature.setMissingReason(resolved.missingReason().getCode());
            feature.setQualityStatus(resolved.missing() ? "MISSING" : qualityStatus(value));
        }
        return feature;
    }

    private void setFeatureValue(RiskDecisionFeature feature, Object value) {
        if (value == null) {
            feature.setDataType("STRING");
        } else if (value instanceof Number) {
            feature.setDataType("NUMBER");
            feature.setValueNumber(new BigDecimal(value.toString()));
        } else if (value instanceof Boolean booleanValue) {
            feature.setDataType("BOOLEAN");
            feature.setValueBool(booleanValue ? FinalFlag.Y.getCode() : FinalFlag.N.getCode());
        } else if (value instanceof LocalDateTime timeValue) {
            feature.setDataType("DATETIME");
            feature.setValueTime(timeValue);
        } else if (value instanceof Map<?, ?> || value instanceof Collection<?>) {
            feature.setDataType("JSON");
            feature.setValueString(jsonMapper.writeValueAsString(value));
        } else {
            feature.setDataType("STRING");
            feature.setValueString(value.toString());
        }
    }

    private void persistRuleHits(DecisionContext context, PersistedNodes persistedNodes, LocalDateTime now) {
        RiskDecision decision = context.getDecision();
        List<RiskDecisionRuleHit> ruleHits = new ArrayList<>(context.getRuleHits());
        for (RiskDecisionRuleHit ruleHit : ruleHits) {
            ruleHit.setDecisionId(decision.getDecisionId());
            ruleHit.setAttemptNo(decision.getAttemptNo());
            if (ruleHit.getNodeRecordId() == null) {
                String nodeId = context.getRuleHitNodeIds().get(ruleHit);
                Long nodeRecordId = nodeId == null ? null : persistedNodes.businessNodeIds().get(nodeId);
                ruleHit.setNodeRecordId(nodeRecordId == null ? persistedNodes.strategyNodeId() : nodeRecordId);
            }
            if (ruleHit.getRuleVersion() == null) {
                ruleHit.setRuleVersion(decision.getStrategyVersion());
            }
            if (ruleHit.getRuleArtifactHash() == null) {
                ruleHit.setRuleArtifactHash(decision.getRuleArtifactHash());
            }
            if (ruleHit.getHitTime() == null) {
                ruleHit.setHitTime(now);
            }
        }
        if (!ruleHits.isEmpty()) {
            requireInserted(decisionRuleHitMapper.insertBatch(ruleHits), "规则命中证据保存失败");
        }
    }

    private void persistModelResults(DecisionContext context, PersistedNodes persistedNodes, LocalDateTime now) {
        RiskDecision decision = context.getDecision();
        List<RiskDecisionModel> models = context.getModelResults();
        List<RiskDecisionModel> pendingInserts = new ArrayList<>();
        for (int index = 0; index < models.size(); index++) {
            RiskDecisionModel model = models.get(index);
            model.setDecisionId(decision.getDecisionId());
            model.setAttemptNo(decision.getAttemptNo());
            if (model.getNodeRecordId() == null) {
                String nodeId = context.getModelNodeIds().get(model);
                Long nodeRecordId = nodeId == null ? null : persistedNodes.businessNodeIds().get(nodeId);
                if (nodeRecordId != null) {
                    model.setNodeRecordId(nodeRecordId);
                    if (model.getDecisionModelId() != null) {
                        requireInserted(decisionModelMapper.updateById(model) > 0, "模型调用节点关联保存失败");
                    }
                }
            }
            if (model.getCallSeq() == null) {
                model.setCallSeq(index + 1);
            }
            if (model.getInputHash() == null && model.getInputSummary() != null) {
                StoredEvidencePayload storedInput = payloadStorage.store(decision.getDecisionId(),
                    decision.getAttemptNo(), "MODEL_INPUT_" + model.getCallSeq(), model.getInputSummary());
                model.setInputSummary(storedInput.summary());
                model.setInputUri(storedInput.uri());
                model.setInputHash(storedInput.hash());
                model.setEncryptionFlag(storedInput.encryptionFlag());
            }
            if (model.getEngineVersion() == null) {
                model.setEngineVersion(decision.getEngineVersion());
            }
            if (model.getModelStatus() == null) {
                throw new ServiceException("模型证据缺少真实执行状态，禁止默认保存为成功");
            }
            if (model.getStartTime() == null) {
                model.setStartTime(now);
            }
            if (model.getEndTime() == null) {
                model.setEndTime(now);
            }
            if (model.getCostTime() == null) {
                model.setCostTime(0L);
            }
            if (model.getEncryptionFlag() == null) {
                model.setEncryptionFlag(FinalFlag.N.getCode());
            }
            if (model.getSensitiveLevel() == null) {
                model.setSensitiveLevel(sensitiveLevel(decision));
            }
            if (model.getDecisionModelId() == null) {
                pendingInserts.add(model);
            }
        }
        if (!pendingInserts.isEmpty()) {
            requireInserted(decisionModelMapper.insertBatch(pendingInserts), "模型调用证据保存失败");
        }
    }

    private void persistOutbox(RiskDecision decision) {
        String eventType = FinalFlag.Y.getCode().equals(decision.getFinalFlag()) ? "DECISION_FINAL" : "DECISION_ROUTE";
        RiskOutboxEvent event = outboxFactory.create(decision, eventType);
        requireInserted(outboxEventMapper.insert(event) > 0, "决策 Outbox 保存失败");
        dispatchOutboxAfterCommit(event.getOutboxId());
        if (decision.getDispositionJson() != null && !decision.getDispositionJson().isBlank()) {
            Map<?, ?> envelope = jsonMapper.readValue(decision.getDispositionJson(), Map.class);
            Object dispositions = envelope.get("dispositions");
            if (dispositions instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> disposition
                        && "STEP_UP".equals(String.valueOf(disposition.get("code")))) {
                        Map<String, Object> details = new LinkedHashMap<>();
                        details.put("instructionType", "STEP_UP_REQUEST");
                        details.put("dispositionCode", "STEP_UP");
                        details.put("requiredVerifications", disposition.get("requiredVerifications"));
                        details.put("target", disposition.get("target"));
                        RiskOutboxEvent instruction = outboxFactory.create(decision, "STEP_UP_REQUEST", details,
                            "STEP_UP");
                        requireInserted(outboxEventMapper.insert(instruction) > 0, "加验指令 Outbox 保存失败");
                        dispatchOutboxAfterCommit(instruction.getOutboxId());
                    }
                }
            }
        }
    }

    private LocalDateTime localDateTime(java.time.Instant value, LocalDateTime fallback) {
        return value == null ? fallback : LocalDateTime.ofInstant(value, java.time.ZoneId.systemDefault());
    }

    private String qualityStatus(Object value) {
        if (value instanceof Number && new BigDecimal(value.toString()).compareTo(BigDecimal.ZERO) == 0) {
            return "ZERO";
        }
        return "NORMAL";
    }

    private String sensitiveLevel(RiskDecision decision) {
        return decision.getSensitiveLevel() == null ? "INTERNAL" : decision.getSensitiveLevel();
    }

    private void requireInserted(boolean inserted, String message) {
        if (!inserted) {
            throw new ServiceException(message);
        }
    }

    private void dispatchOutboxAfterCommit(Long outboxId) {
        if (outboxDispatchService != null && outboxId != null) {
            outboxDispatchService.dispatchAfterCommit(outboxId);
        }
    }
}
