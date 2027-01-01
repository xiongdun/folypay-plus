package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.strategy.FraudScorecardCatalog;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskModelBo;
import com.folypay.risk.domain.bo.RiskModelVersionBo;
import com.folypay.risk.domain.bo.RiskYDefBo;
import com.folypay.risk.domain.vo.RiskModelVersionVo;
import com.folypay.risk.domain.vo.RiskModelVo;
import com.folypay.risk.domain.vo.RiskYDefVo;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.CandidateRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/** 反欺诈候选评分卡与策略草稿编排；只登记草稿，不生成审批、回归、部署或发布证据。 */
@Service
@RequiredArgsConstructor
public class FraudBaselineCandidateProvisioningService {

    private static final String ENGINE_VERSION = "ENGINE-1";
    private static final String NOT_CREATED_STRATEGY_STATUS = "NOT_CREATED";
    private final FraudVariableInitializationService variableInitializationService;
    private final RiskYDefMapper yDefMapper;
    private final IRiskYDefService yDefService;
    private final RiskModelMapper modelMapper;
    private final IRiskModelService modelService;
    private final RiskModelVersionMapper modelVersionMapper;
    private final IRiskModelVersionService modelVersionService;

    /**
     * 幂等准备反欺诈评分卡与Y定义；反欺诈已并入授信策略阶段，本命令不再创建或发布独立
     * {@code FRAUD} 场景策略草稿，任何审批/部署/发布均不在本命令职责内。
     */
    @Transactional(rollbackFor = Exception.class)
    public FraudCandidateDraftResult prepareCandidateDraft(CandidateRegistration registration) {
        validateRegistration(registration);
        FraudVariableInitializationService.InitializationResult initialized = variableInitializationService.initialize();
        Long yDefId = ensureFraudYDef();
        ModelDraft model = ensureModelDraft(registration, initialized.variableSetId(), yDefId);
        return new FraudCandidateDraftResult(initialized.variableSetId(), initialized.variableSetArtifactHash(), yDefId,
            model.modelId(), model.modelVersionId(), model.artifactHash(), model.status(),
            null, null, NOT_CREATED_STRATEGY_STATUS);
    }

    private void validateRegistration(CandidateRegistration registration) {
        if (registration == null || registration.developerId() == null || registration.trainingStartTime() == null
            || registration.trainingEndTime() == null
            || !registration.trainingStartTime().isBefore(registration.trainingEndTime())
            || registration.trainingSampleCount() == null || registration.trainingSampleCount() <= 0) {
            throw new ServiceException("反欺诈候选模型开发负责人、训练起止时间和正数训练样本量不能为空");
        }
    }

    private Long ensureFraudYDef() {
        RiskYDef existing = yDefMapper.selectByCodeAndVersion(FraudScorecardCatalog.YDEF_CODE,
            FraudScorecardCatalog.YDEF_VERSION);
        if (existing != null) {
            if (!"PUBLISHED".equals(existing.getYStatus())) {
                RiskYDefVo published = yDefService.publish(existing.getYDefId());
                if (published == null || !"PUBLISHED".equals(published.getYStatus())) {
                    throw new ServiceException("反欺诈Y定义发布失败");
                }
            }
            return existing.getYDefId();
        }
        RiskYDefBo bo = new RiskYDefBo();
        bo.setYCode(FraudScorecardCatalog.YDEF_CODE);
        bo.setYName(FraudScorecardCatalog.YDEF_NAME);
        bo.setVersionNo(FraudScorecardCatalog.YDEF_VERSION);
        bo.setBusinessDefinition("申请或贷后调查被确认为欺诈的正样本表现定义");
        bo.setDefinitionJson("{\"target\":\"CONFIRMED_FRAUD\",\"productTypes\":[\"CASH\",\"INSTALLMENT\"]}");
        bo.setObservationDays(0);
        bo.setPerformanceDays(1);
        bo.setGoodDefinition("经调查未确认为欺诈且不存在确认欺诈事实");
        bo.setBadDefinition("人工调查、司法或反欺诈闭环确认为欺诈");
        bo.setIndeterminateDefinition("调查未完成或证据不足");
        bo.setMaturityRule("{\"trigger\":\"CONFIRMED_FRAUD\",\"immediate\":true}");
        bo.setRemark("CANDIDATE_DRAFT");
        RiskYDefVo created = yDefService.insertByBo(bo);
        Long id = created != null && created.getYDefId() != null ? created.getYDefId() : bo.getYDefId();
        if (id == null) {
            throw new ServiceException("反欺诈Y定义保存后缺少ID");
        }
        RiskYDefVo published = yDefService.publish(id);
        if (published == null || !"PUBLISHED".equals(published.getYStatus())) {
            throw new ServiceException("反欺诈Y定义发布失败");
        }
        return id;
    }

    private ModelDraft ensureModelDraft(CandidateRegistration registration, Long variableSetId, Long yDefId) {
        RiskModel model = modelMapper.selectByCode(FraudScorecardCatalog.MODEL_CODE);
        Long modelId;
        if (model == null) {
            RiskModelBo bo = new RiskModelBo();
            bo.setModelCode(FraudScorecardCatalog.MODEL_CODE);
            bo.setModelName(FraudScorecardCatalog.MODEL_NAME);
            bo.setModelPurpose(FraudScorecardCatalog.MODEL_PURPOSE);
            bo.setSceneCode(FraudScorecardCatalog.SCENE_CODE);
            bo.setAlgorithmType("SCORECARD");
            bo.setOwnerId(registration.developerId());
            bo.setDescription("独立输出fraudScore的反欺诈综合评分卡候选草稿");
            bo.setRemark("CANDIDATE_DRAFT");
            RiskModelVo registered = modelService.register(bo);
            modelId = registered != null && registered.getModelId() != null ? registered.getModelId() : bo.getModelId();
        } else {
            if (!FraudScorecardCatalog.SCENE_CODE.equals(model.getSceneCode())
                || !"SCORECARD".equalsIgnoreCase(model.getAlgorithmType())
                || "RETIRED".equals(model.getModelStatus())) {
                throw new ServiceException("已有反欺诈评分卡主档与候选契约不一致或已退役");
            }
            modelId = model.getModelId();
        }
        if (modelId == null) {
            throw new ServiceException("反欺诈评分卡主档保存后缺少ID");
        }
        String content = FraudScorecardCatalog.scorecardJson();
        String hash = EncryptUtils.encryptBySha256(content);
        RiskModelVersion existing = modelVersionMapper.selectByModelAndVersion(modelId,
            FraudScorecardCatalog.MODEL_VERSION);
        if (existing != null) {
            if (!hash.equalsIgnoreCase(existing.getArtifactHash())
                || !Objects.equals(variableSetId, existing.getVariableSetId())
                || !Objects.equals(yDefId, existing.getYDefId()) || "RETIRED".equals(existing.getVersionStatus())) {
                throw new ServiceException("已存在反欺诈评分卡V1但与候选草稿契约不一致或已退役");
            }
            return new ModelDraft(modelId, existing.getModelVersionId(), hash, existing.getVersionStatus());
        }
        RiskModelVersionBo bo = new RiskModelVersionBo();
        bo.setModelId(modelId);
        bo.setVersionNo(FraudScorecardCatalog.MODEL_VERSION);
        bo.setAlgorithmType("SCORECARD");
        bo.setVariableSetId(variableSetId);
        bo.setVariableSetVersion("V1");
        bo.setYDefId(yDefId);
        bo.setArtifactType(FraudScorecardCatalog.ARTIFACT_TYPE);
        bo.setArtifactUri(FraudScorecardCatalog.MODEL_ARTIFACT_URI);
        bo.setArtifactHash(hash);
        bo.setEngineVersion(ENGINE_VERSION);
        bo.setConfigJson(content);
        bo.setDeveloperId(registration.developerId());
        bo.setTrainingScope(registration.trainingScope());
        bo.setTrainingStartTime(registration.trainingStartTime());
        bo.setTrainingEndTime(registration.trainingEndTime());
        bo.setTrainingSampleCount(registration.trainingSampleCount());
        bo.setRemark("反欺诈评分卡候选草稿，未验证未部署");
        RiskModelVersionVo created = modelVersionService.createNewVersion(bo);
        Long versionId = created != null && created.getModelVersionId() != null ? created.getModelVersionId()
            : bo.getModelVersionId();
        return new ModelDraft(modelId, versionId, hash, created != null ? created.getVersionStatus() : "DRAFT");
    }

    private record ModelDraft(Long modelId, Long modelVersionId, String artifactHash, String status) {
    }

    /** 反欺诈候选草稿结果；state 由持久化版本状态返回，不代表已批准或在线。 */
    public record FraudCandidateDraftResult(Long variableSetId, String variableSetArtifactHash, Long yDefId,
                                            Long modelId, Long modelVersionId, String modelArtifactHash,
                                            String modelStatus, Long strategyId, Long strategyVersionId,
                                            String strategyStatus) {
    }
}
