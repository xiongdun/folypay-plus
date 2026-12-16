package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.core.evidence.StoredEvidencePayload;
import com.folypay.risk.core.model.ModelExecutionRequest;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelExecutor;
import com.folypay.risk.core.model.ModelInvocationCommand;
import com.folypay.risk.core.model.ModelInvocationResult;
import com.folypay.risk.core.model.OnlineModelArtifact;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 每次模型调用独立执行并追加决策证据，多模型不得合并版本或调用记录。 */
@Service
@RequiredArgsConstructor
public class ModelInvocationService {

    private final IRiskModelVersionService modelVersionService;
    private final RiskDecisionModelMapper decisionModelMapper;
    private final EvidencePayloadStorage payloadStorage;
    private final JsonMapper jsonMapper;
    private final List<ModelExecutor> modelExecutors;

    @Autowired(required = false)
    private RiskOperationalMetrics operationalMetrics;

    /** 执行一次模型调用，成功或执行失败均独立保存输入、输出、版本、耗时和状态。 */
    public ModelInvocationResult execute(ModelInvocationCommand command) {
        long startNanos = System.nanoTime();
        String model = command == null ? "UNKNOWN" : String.valueOf(command.modelVersionId());
        String status = "FAIL";
        try {
            ModelInvocationResult result = doExecute(command);
            status = result.evidence().getModelStatus();
            model = result.evidence().getModelCode();
            return result;
        } finally {
            if (operationalMetrics != null) {
                operationalMetrics.recordModelInvocation(model, status, System.nanoTime() - startNanos);
            }
        }
    }

    private ModelInvocationResult doExecute(ModelInvocationCommand command) {
        validate(command);
        LocalDateTime startTime = LocalDateTime.now();
        long startNanos = System.nanoTime();
        OnlineModelArtifact artifact = modelVersionService.loadOnline(command.modelVersionId());
        RiskDecisionModel evidence = new RiskDecisionModel();
        evidence.setDecisionId(command.decisionId());
        evidence.setNodeRecordId(command.nodeRecordId());
        evidence.setAttemptNo(command.attemptNo());
        evidence.setCallSeq(command.callSeq());
        evidence.setModelId(artifact.modelId());
        evidence.setModelVersionId(artifact.modelVersionId());
        evidence.setModelCode(artifact.metadata().modelCode());
        evidence.setModelVersion(artifact.metadata().modelVersion());
        evidence.setArtifactUri(artifact.artifactUri());
        evidence.setArtifactHash(artifact.metadata().artifactHash());
        evidence.setEngineVersion(artifact.engineVersion());
        evidence.setSensitiveLevel("INTERNAL");
        evidence.setStartTime(startTime);
        try {
            String inputJson = jsonMapper.writeValueAsString(new TreeMap<>(command.inputs()));
            evidence.setInputSummary(inputJson);
            evidence.setInputUri("");
            evidence.setInputHash(EncryptUtils.encryptBySha256(inputJson));
            evidence.setEncryptionFlag("N");
            StoredEvidencePayload stored = payloadStorage.store(command.decisionId(), command.attemptNo(),
                "MODEL_INPUT_" + command.callSeq(), inputJson);
            evidence.setInputSummary(stored.summary());
            evidence.setInputUri(stored.uri());
            evidence.setInputHash(stored.hash());
            evidence.setEncryptionFlag(stored.encryptionFlag());
            ModelExecutor executor = modelExecutors.stream()
                .filter(candidate -> candidate.supportedModelType().equalsIgnoreCase(artifact.metadata().modelType()))
                .findFirst().orElseThrow(() -> new ServiceException("模型类型无可用执行器: " + artifact.metadata().modelType()));
            ModelExecutionResult result = executor.execute(new ModelExecutionRequest(artifact.metadata(),
                artifact.artifactContent(), command.inputs()));
            evidence.setOutputData(jsonMapper.writeValueAsString(result));
            evidence.setScore(result.score());
            evidence.setRiskLevel(result.grade());
            evidence.setReasonCode(truncate(String.join(",", result.reasonCodes()), 64));
            evidence.setModelStatus("SUCCESS");
            finish(evidence, startNanos);
            insertEvidence(evidence);
            return new ModelInvocationResult(result, evidence);
        } catch (RuntimeException exception) {
            evidence.setModelStatus("FAIL");
            evidence.setErrorMsg(truncate(StringUtils.isBlank(exception.getMessage())
                ? exception.getClass().getSimpleName() : exception.getMessage(), 1000));
            evidence.setOutputData("");
            finish(evidence, startNanos);
            insertEvidence(evidence);
            throw new ServiceException("模型调用失败，已独立保存失败证据: " + evidence.getModelCode(), exception);
        }
    }

    private void validate(ModelInvocationCommand command) {
        if (command == null || command.decisionId() == null || command.attemptNo() == null || command.attemptNo() < 0
            || command.callSeq() == null || command.callSeq() <= 0 || command.modelVersionId() == null) {
            throw new ServiceException("模型调用的决策ID、尝试号、调用顺序和模型版本ID必须完整");
        }
        Map<String, ?> inputs = command.inputs();
        if (inputs == null) {
            throw new ServiceException("模型调用输入不能为null");
        }
    }

    private void finish(RiskDecisionModel evidence, long startNanos) {
        evidence.setEndTime(LocalDateTime.now());
        evidence.setCostTime(Math.max(0, (System.nanoTime() - startNanos) / 1_000_000));
    }

    private void insertEvidence(RiskDecisionModel evidence) {
        if (decisionModelMapper.insert(evidence) <= 0 || evidence.getDecisionModelId() == null) {
            throw new ServiceException("模型调用证据保存失败: " + evidence.getModelCode());
        }
    }

    private String truncate(String value, int maximum) {
        return value == null || value.length() <= maximum ? value : value.substring(0, maximum);
    }
}
