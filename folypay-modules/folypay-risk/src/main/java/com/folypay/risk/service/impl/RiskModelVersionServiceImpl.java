package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache.BuiltArtifact;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.model.ModelValidationGate;
import com.folypay.risk.core.model.OnlineModelArtifact;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskModelVersionBo;
import com.folypay.risk.domain.vo.RiskModelVersionVo;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelValidationMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.IRiskModelVersionService;
import com.folypay.risk.service.VariableQualityPublishGate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** 风险模型版本、独立验证、制品完整性、部署和退役服务实现。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RiskModelVersionServiceImpl extends ServiceImpl<RiskModelVersionMapper, RiskModelVersion>
    implements IRiskModelVersionService {

    private static final int MAX_VERSION_CONFLICT_RETRIES = 8;
    private static final Set<String> EDITABLE_STATUSES = Set.of("DRAFT", "REJECTED", "VALIDATING", "PENDING_APPROVAL");
    private static final Set<String> ONLINE_STATUSES = Set.of("APPROVED", "DEPLOYED", "CHALLENGER", "DEGRADED",
        "STANDBY");
    private static final Set<String> REJECTABLE_STATUSES = Set.of("DRAFT", "VALIDATING", "PENDING_APPROVAL");
    private static final Set<String> STANDBY_ALLOWED_STATUSES = Set.of("APPROVED", "CHALLENGER", "DEGRADED");
    private static final Set<String> SUPPORTED_ALGORITHM_TYPES = Set.of("SCORECARD", "PMML", "ML_SERVICE");

    private final RiskModelVersionMapper modelVersionMapper;
    private final RiskModelMapper modelMapper;
    private final RiskYDefMapper yDefMapper;
    private final RiskModelValidationMapper validationMapper;
    private final ModelValidationGate validationGate;

    @Autowired(required = false)
    private VariableQualityPublishGate variableQualityPublishGate;

    @Autowired(required = false)
    private RiskDecisionArtifactCache decisionArtifactCache;

    @Override
    public RiskModelVersionVo queryById(Long modelVersionId) {
        return modelVersionMapper.selectVoById(modelVersionId);
    }

    @Override
    public PageResult<RiskModelVersionVo> queryPageList(RiskModelVersionBo bo, PageQuery pageQuery) {
        Page<RiskModelVersionVo> result = modelVersionMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskModelVersionVo> queryList(RiskModelVersionBo bo) {
        return modelVersionMapper.selectVoList(buildQueryWrapper(bo));
    }

    @Override
    public List<RiskModelVersionVo> queryByModelId(Long modelId) {
        return MapstructUtils.convert(modelVersionMapper.selectList(QueryBuilder.lambda(RiskModelVersion.class)
            .eq(RiskModelVersion::getModelId, modelId).orderByDesc(RiskModelVersion::getModelVersionId).build()),
            RiskModelVersionVo.class);
    }

    private LambdaQueryWrapper<RiskModelVersion> buildQueryWrapper(RiskModelVersionBo bo) {
        return QueryBuilder.lambda(RiskModelVersion.class)
            .eqIfPresent(RiskModelVersion::getModelId, bo.getModelId())
            .eqIfText(RiskModelVersion::getVersionNo, bo.getVersionNo())
            .eqIfText(RiskModelVersion::getVersionStatus, bo.getVersionStatus())
            .orderByDesc(RiskModelVersion::getModelVersionId).build();
    }

    @Override
    public RiskModelVersionVo createNewVersion(RiskModelVersionBo bo) {
        RiskModelVersion candidate = MapstructUtils.convert(bo, RiskModelVersion.class);
        candidate.setModelVersionId(null);
        validateRegistration(candidate);
        candidate.setVersionStatus("DRAFT");
        candidate.setApprovalStatus("PENDING");
        candidate.setApprovedBy(null);
        candidate.setApprovedTime(null);
        candidate.setApprovalOpinion("");
        candidate.setDeployedTime(null);
        candidate.setRetiredTime(null);
        candidate.setRetireReason("");
        boolean automaticVersion = StringUtils.isBlank(candidate.getVersionNo());
        for (int attempt = 0; attempt < MAX_VERSION_CONFLICT_RETRIES; attempt++) {
            if (automaticVersion) {
                candidate.setVersionNo(nextVersion(candidate.getModelId()));
            }
            try {
                if (modelVersionMapper.insert(candidate) <= 0) {
                    throw new ServiceException("模型版本保存失败");
                }
                bo.setModelVersionId(candidate.getModelVersionId());
                bo.setVersionNo(candidate.getVersionNo());
                return MapstructUtils.convert(candidate, RiskModelVersionVo.class);
            } catch (DuplicateKeyException exception) {
                RiskModelVersion existing = findByVersion(candidate.getModelId(), candidate.getVersionNo());
                if (existing != null && sameRegistration(existing, candidate)) {
                    return MapstructUtils.convert(existing, RiskModelVersionVo.class);
                }
                if (!automaticVersion) {
                    throw new ServiceException("模型版本号已存在且制品登记不同: " + candidate.getVersionNo(), exception);
                }
                candidate.setModelVersionId(null);
            }
        }
        throw new ServiceException("并发分配模型版本号失败，请重试");
    }

    private String nextVersion(Long modelId) {
        long maximum = 0;
        List<RiskModelVersion> versions = modelVersionMapper.selectList(QueryBuilder.lambda(RiskModelVersion.class)
            .eq(RiskModelVersion::getModelId, modelId).build());
        for (RiskModelVersion version : versions) {
            String value = version.getVersionNo();
            if (value != null && value.matches("V?\\d+")) {
                maximum = Math.max(maximum, Long.parseLong(value.startsWith("V") ? value.substring(1) : value));
            }
        }
        return "V" + (maximum + 1);
    }

    private RiskModelVersion findByVersion(Long modelId, String versionNo) {
        return modelVersionMapper.selectOne(QueryBuilder.lambda(RiskModelVersion.class)
            .eq(RiskModelVersion::getModelId, modelId).eq(RiskModelVersion::getVersionNo, versionNo).build());
    }

    private boolean sameRegistration(RiskModelVersion left, RiskModelVersion right) {
        return Objects.equals(left.getModelId(), right.getModelId())
            && Objects.equals(left.getVersionNo(), right.getVersionNo())
            && Objects.equals(left.getArtifactUri(), right.getArtifactUri())
            && Objects.equals(left.getArtifactHash(), right.getArtifactHash())
            && Objects.equals(left.getConfigJson(), right.getConfigJson())
            && Objects.equals(left.getVariableSetId(), right.getVariableSetId())
            && Objects.equals(left.getVariableSetVersion(), right.getVariableSetVersion())
            && Objects.equals(left.getYDefId(), right.getYDefId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateByBo(RiskModelVersionBo bo) {
        RiskModelVersion existing = requireVersion(bo.getModelVersionId());
        if (!EDITABLE_STATUSES.contains(existing.getVersionStatus())) {
            throw new ServiceException("已批准、部署或退役模型版本不可修改，请创建新版本");
        }
        Long validations = validationMapper.selectCount(QueryBuilder.lambda(RiskModelValidation.class)
            .eq(RiskModelValidation::getModelVersionId, existing.getModelVersionId()).build());
        if (validations > 0) {
            throw new ServiceException("已有验证记录的模型版本不可修改，请创建新版本并重新验证");
        }
        RiskModelVersion update = MapstructUtils.convert(bo, RiskModelVersion.class);
        if (!Objects.equals(existing.getModelId(), update.getModelId())
            || !Objects.equals(existing.getVersionNo(), update.getVersionNo())) {
            throw new ServiceException("模型归属和版本号不可修改");
        }
        validateRegistration(update);
        update.setVersionStatus("DRAFT");
        update.setApprovalStatus("PENDING");
        update.setApprovedBy(null);
        update.setApprovedTime(null);
        update.setApprovalOpinion("");
        update.setDeployedTime(null);
        update.setRetiredTime(null);
        update.setRetireReason("");
        boolean updated = modelVersionMapper.updateById(update) > 0;
        if (updated) {
            advanceEpoch("model-updated:" + existing.getModelVersionId());
        }
        return updated;
    }

    private void validateRegistration(RiskModelVersion version) {
        RiskModel model = version == null || version.getModelId() == null ? null : modelMapper.selectById(version.getModelId());
        if (model == null) {
            throw new ServiceException("模型主档不存在，无法登记版本");
        }
        RiskYDef yDef = version.getYDefId() == null ? null : yDefMapper.selectById(version.getYDefId());
        if (yDef == null || !"PUBLISHED".equals(yDef.getYStatus())) {
            throw new ServiceException("模型版本必须绑定已发布的Y定义");
        }
        String algorithmType = StringUtils.blankToDefault(version.getAlgorithmType(), "")
            .trim().toUpperCase(Locale.ROOT);
        if (!SUPPORTED_ALGORITHM_TYPES.contains(algorithmType)) {
            throw new ServiceException("不支持的模型算法类型: " + version.getAlgorithmType()
                + "，仅支持 SCORECARD/PMML/ML_SERVICE");
        }
        version.setAlgorithmType(algorithmType);
        if (!algorithmType.equalsIgnoreCase(StringUtils.blankToDefault(model.getAlgorithmType(), "").trim())) {
            throw new ServiceException("版本算法类型必须与模型主档一致");
        }
        if (version.getVariableSetId() == null || StringUtils.isBlank(version.getVariableSetVersion())
            || StringUtils.isBlank(version.getArtifactUri()) || StringUtils.isBlank(version.getArtifactType())
            || StringUtils.isBlank(version.getEngineVersion()) || StringUtils.isBlank(version.getConfigJson())
            || version.getDeveloperId() == null) {
            throw new ServiceException("变量集、制品URI/类型/内容、引擎及开发负责人均不能为空");
        }
        if (version.getTrainingStartTime() == null || version.getTrainingEndTime() == null
            || !version.getTrainingStartTime().isBefore(version.getTrainingEndTime())
            || version.getTrainingSampleCount() == null || version.getTrainingSampleCount() <= 0) {
            throw new ServiceException("训练样本范围、截止时间和样本数必须完整");
        }
        verifyArtifact(version, version.getConfigJson());
        version.setArtifactSize((long) version.getConfigJson().getBytes(StandardCharsets.UTF_8).length);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskModelVersionVo approve(Long modelVersionId, Long approverId, String opinion, String artifactContent) {
        if (approverId == null || StringUtils.isBlank(opinion)) {
            throw new ServiceException("部署批准人和审批意见不能为空");
        }
        RiskModelVersion version = requireVersion(modelVersionId);
        if (!EDITABLE_STATUSES.contains(version.getVersionStatus())
            || "REJECTED".equals(version.getVersionStatus())) {
            throw new ServiceException("模型版本已批准、驳回、部署或退役，不能直接批准");
        }
        verifyArtifact(version, artifactContent);
        validationGate.assertPublishable(version, validations(modelVersionId));
        assertVariableQuality(version);
        version.setVersionStatus("APPROVED");
        version.setApprovalStatus("APPROVED");
        version.setApprovedBy(approverId);
        version.setApprovedTime(LocalDateTime.now());
        version.setApprovalOpinion(opinion);
        if (modelVersionMapper.updateById(version) <= 0) {
            throw new ServiceException("模型版本批准失败");
        }
        advanceEpoch("model-approved:" + modelVersionId);
        return MapstructUtils.convert(version, RiskModelVersionVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskModelVersionVo deploy(Long modelVersionId) {
        RiskModelVersion version = requireVersion(modelVersionId);
        RiskModel model = requireModel(version.getModelId());
        if ("DEPLOYED".equals(version.getVersionStatus())
            && Objects.equals(model.getChampionVersionId(), modelVersionId)) {
            return MapstructUtils.convert(version, RiskModelVersionVo.class);
        }
        if (!("APPROVED".equals(version.getVersionStatus()) || "STANDBY".equals(version.getVersionStatus()))
            || !"APPROVED".equals(version.getApprovalStatus())
            || version.getApprovedBy() == null || version.getApprovedTime() == null) {
            throw new ServiceException("模型版本未经部署批准或不在备用状态，禁止上线");
        }
        verifyArtifact(version, version.getConfigJson());
        validationGate.assertPublishable(version, validations(modelVersionId));
        assertVariableQuality(version);
        version.setVersionStatus("DEPLOYED");
        version.setDeployedTime(LocalDateTime.now());
        model.setCurrentVersion(version.getVersionNo());
        model.setChampionVersionId(version.getModelVersionId());
        model.setModelStatus("DEPLOYED");
        if (modelVersionMapper.updateById(version) <= 0 || modelMapper.updateById(model) <= 0) {
            throw new ServiceException("模型部署状态保存失败");
        }
        advanceEpoch("model-deployed:" + modelVersionId);
        return MapstructUtils.convert(version, RiskModelVersionVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskModelVersionVo reject(Long modelVersionId, Long approverId, String opinion) {
        if (approverId == null || StringUtils.isBlank(opinion)) {
            throw new ServiceException("驳回审批人和驳回原因不能为空");
        }
        RiskModelVersion version = requireVersion(modelVersionId);
        if ("REJECTED".equals(version.getVersionStatus())) {
            return MapstructUtils.convert(version, RiskModelVersionVo.class);
        }
        if (!REJECTABLE_STATUSES.contains(version.getVersionStatus())) {
            throw new ServiceException("已批准、部署或退役模型版本不可驳回，驳回仅适用于待审批版本");
        }
        version.setVersionStatus("REJECTED");
        version.setApprovalStatus("REJECTED");
        version.setApprovedBy(approverId);
        version.setApprovedTime(LocalDateTime.now());
        version.setApprovalOpinion(opinion.trim());
        version.setUpdateBy(approverId);
        if (modelVersionMapper.updateById(version) <= 0) {
            throw new ServiceException("模型版本驳回状态保存失败");
        }
        advanceEpoch("model-rejected:" + modelVersionId);
        return MapstructUtils.convert(version, RiskModelVersionVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskModelVersionVo standby(Long modelVersionId, Long operatorId, String reason) {
        if (operatorId == null || StringUtils.isBlank(reason)) {
            throw new ServiceException("备用切换操作人和原因不能为空");
        }
        RiskModelVersion version = requireVersion(modelVersionId);
        if ("STANDBY".equals(version.getVersionStatus())) {
            return MapstructUtils.convert(version, RiskModelVersionVo.class);
        }
        if (!STANDBY_ALLOWED_STATUSES.contains(version.getVersionStatus())) {
            throw new ServiceException("仅已批准、挑战者或降级版本可标记为备用版本");
        }
        RiskModel model = requireModel(version.getModelId());
        if (Objects.equals(model.getChampionVersionId(), modelVersionId)) {
            throw new ServiceException("当前冠军版本不可直接标记为备用版本");
        }
        version.setVersionStatus("STANDBY");
        version.setUpdateBy(operatorId);
        version.setRemark(appendTrace(version.getRemark(), "STANDBY by " + operatorId + ": " + reason.trim()));
        if (modelVersionMapper.updateById(version) <= 0) {
            throw new ServiceException("模型备用版本状态保存失败");
        }
        advanceEpoch("model-standby:" + modelVersionId);
        return MapstructUtils.convert(version, RiskModelVersionVo.class);
    }

    private String appendTrace(String remark, String trace) {
        String combined = StringUtils.isBlank(remark) ? trace : remark + " | " + trace;
        return combined.length() <= 500 ? combined : combined.substring(combined.length() - 500);
    }

    @Override
    public OnlineModelArtifact loadOnline(Long modelVersionId) {
        if (decisionArtifactCache != null) {
            return decisionArtifactCache.getOrLoad(RiskDecisionArtifactCache.Kind.MODEL,
                String.valueOf(modelVersionId), OnlineModelArtifact.class,
                (artifact, artifactHash) -> validateCachedArtifact(modelVersionId, artifact, artifactHash),
                () -> buildOnlineModelArtifact(modelVersionId));
        }
        RiskModelVersion version = requireVersion(modelVersionId);
        return loadOnline(version, version.getConfigJson());
    }

    private BuiltArtifact<OnlineModelArtifact> buildOnlineModelArtifact(Long modelVersionId) {
        RiskModelVersion version = requireVersion(modelVersionId);
        OnlineModelArtifact artifact = loadOnline(version, version.getConfigJson());
        return new BuiltArtifact<>(version.getArtifactHash(), artifact);
    }

    private void validateCachedArtifact(Long modelVersionId, OnlineModelArtifact artifact, String artifactHash) {
        if (artifact == null || artifact.metadata() == null || artifact.artifactContent() == null
            || !Objects.equals(modelVersionId, artifact.modelVersionId())
            || !artifact.metadata().approved()
            || artifactHash == null || !artifactHash.equalsIgnoreCase(artifact.metadata().artifactHash())
            || !artifactHash.equalsIgnoreCase(EncryptUtils.encryptBySha256(artifact.artifactContent()))) {
            throw new ServiceException("共享模型制品哈希、审批元数据或版本不一致: " + modelVersionId);
        }
    }

    private void advanceEpoch(String reason) {
        if (decisionArtifactCache != null) {
            decisionArtifactCache.advanceEpoch(reason);
        }
    }

    @Override
    public OnlineModelArtifact loadOnline(Long modelVersionId, String artifactContent) {
        return loadOnline(requireVersion(modelVersionId), artifactContent);
    }

    private OnlineModelArtifact loadOnline(RiskModelVersion version, String artifactContent) {
        Long modelVersionId = version.getModelVersionId();
        RiskModel model = requireModel(version.getModelId());
        if (!ONLINE_STATUSES.contains(version.getVersionStatus()) || !"APPROVED".equals(version.getApprovalStatus())
            || version.getApprovedBy() == null || version.getApprovedTime() == null || "RETIRED".equals(model.getModelStatus())) {
            throw new ServiceException("模型版本未批准、已退役或模型主档不可用，拒绝在线加载: " + modelVersionId);
        }
        verifyArtifact(version, artifactContent);
        validationGate.assertPublishable(version, validations(modelVersionId));
        ModelMetadata metadata = new ModelMetadata(model.getModelCode(), version.getAlgorithmType(), version.getVersionNo(),
            String.valueOf(version.getVariableSetId()), version.getVariableSetVersion(), version.getArtifactHash(), true,
            version.getEngineVersion());
        return new OnlineModelArtifact(model.getModelId(), modelVersionId, version.getArtifactUri(),
            version.getEngineVersion(), artifactContent, metadata);
    }

    private void assertVariableQuality(RiskModelVersion version) {
        if (variableQualityPublishGate != null) {
            variableQualityPublishGate.assertPublishable(version.getVariableSetId(), version.getVariableSetVersion());
        }
    }

    private void verifyArtifact(RiskModelVersion version, String artifactContent) {
        if (StringUtils.isBlank(artifactContent) || StringUtils.isBlank(version.getArtifactHash())
            || !version.getArtifactHash().matches("(?i)[0-9a-f]{64}")) {
            throw new ServiceException("模型制品内容或登记SHA-256哈希不完整");
        }
        String actualHash = EncryptUtils.encryptBySha256(artifactContent);
        if (!version.getArtifactHash().equalsIgnoreCase(actualHash)) {
            log.warn("模型制品完整性安全告警: modelVersionId={}, registeredHash={}, actualHash={}",
                version.getModelVersionId(), version.getArtifactHash(), actualHash);
            throw new ServiceException("安全告警：模型制品哈希不匹配，拒绝批准或在线加载: " + version.getModelVersionId());
        }
    }

    private List<RiskModelValidation> validations(Long modelVersionId) {
        return validationMapper.selectList(QueryBuilder.lambda(RiskModelValidation.class)
            .eq(RiskModelValidation::getModelVersionId, modelVersionId)
            .orderByDesc(RiskModelValidation::getValidationId).build());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskModelVersionVo retire(Long modelVersionId, Long operatorId, String reason) {
        if (operatorId == null || StringUtils.isBlank(reason)) {
            throw new ServiceException("退役授权人和退役原因不能为空");
        }
        RiskModelVersion version = requireVersion(modelVersionId);
        if ("RETIRED".equals(version.getVersionStatus())) {
            return MapstructUtils.convert(version, RiskModelVersionVo.class);
        }
        if (!ONLINE_STATUSES.contains(version.getVersionStatus())) {
            throw new ServiceException("仅已批准或部署链路中的模型版本可以退役");
        }
        RiskModel model = requireModel(version.getModelId());
        version.setVersionStatus("RETIRED");
        version.setRetiredTime(LocalDateTime.now());
        version.setRetireReason(reason);
        version.setUpdateBy(operatorId);
        if (Objects.equals(model.getChampionVersionId(), modelVersionId)) {
            model.setChampionVersionId(null);
            model.setCurrentVersion("");
            model.setModelStatus("RETIRED");
            model.setUpdateBy(operatorId);
            if (modelMapper.updateById(model) <= 0) {
                throw new ServiceException("模型主档退役状态保存失败");
            }
        }
        if (modelVersionMapper.updateById(version) <= 0) {
            throw new ServiceException("模型版本退役状态保存失败");
        }
        advanceEpoch("model-retired:" + modelVersionId);
        return MapstructUtils.convert(version, RiskModelVersionVo.class);
    }

    private RiskModelVersion requireVersion(Long modelVersionId) {
        RiskModelVersion version = modelVersionId == null ? null : modelVersionMapper.selectById(modelVersionId);
        if (version == null) {
            throw new ServiceException("模型版本不存在: " + modelVersionId);
        }
        return version;
    }

    private RiskModel requireModel(Long modelId) {
        RiskModel model = modelId == null ? null : modelMapper.selectById(modelId);
        if (model == null) {
            throw new ServiceException("模型主档不存在: " + modelId);
        }
        return model;
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("模型历史版本、制品及验证证据不允许删除");
    }
}
