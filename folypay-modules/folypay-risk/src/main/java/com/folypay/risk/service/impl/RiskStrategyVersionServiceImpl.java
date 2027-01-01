package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.common.json.utils.JsonUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache.BuiltArtifact;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.CompiledStrategySnapshot;
import com.folypay.risk.core.strategy.ResolvedSubStrategy;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDegradePolicy;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyDependencyValidator;
import com.folypay.risk.core.strategy.StrategyRegressionReport;
import com.folypay.risk.core.strategy.StrategyRegressionSample;
import com.folypay.risk.core.strategy.StrategyRegressionService;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyValidationException;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.bo.RiskStrategyVersionBo;
import com.folypay.risk.domain.vo.RiskStrategyVersionVo;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.IRiskStrategyNodeService;
import com.folypay.risk.service.IRiskStrategyVersionService;
import com.folypay.risk.service.VariableQualityPublishGate;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 风险策略版本、不可变制品和发布门禁服务实现。
 */
@Service
@RequiredArgsConstructor
public class RiskStrategyVersionServiceImpl extends ServiceImpl<RiskStrategyVersionMapper, RiskStrategyVersion>
    implements IRiskStrategyVersionService {

    private static final int MAX_VERSION_CONFLICT_RETRIES = 8;
    private static final Set<String> EDITABLE_STATUSES = Set.of("DRAFT", "REJECTED", "VALIDATING");
    private static final Set<String> FROZEN_STATUSES = Set.of("APPROVED", "PUBLISHED", "RETIRED");

    private final RiskStrategyVersionMapper strategyVersionMapper;
    private final RiskStrategyMapper strategyMapper;
    private final IRiskStrategyNodeService strategyNodeService;
    private final StrategyCompiler strategyCompiler;
    private final StrategyDefinitionCodec definitionCodec;
    private final StrategyDependencyValidator dependencyValidator;
    private final StrategyRegressionService regressionService;

    @Autowired(required = false)
    private VariableQualityPublishGate variableQualityPublishGate;

    @Autowired(required = false)
    private RiskDecisionArtifactCache decisionArtifactCache;

    @Override
    public RiskStrategyVersionVo queryById(Long strategyVersionId) {
        return strategyVersionMapper.selectVoById(strategyVersionId);
    }

    @Override
    public PageResult<RiskStrategyVersionVo> queryPageList(RiskStrategyVersionBo bo, PageQuery pageQuery) {
        Page<RiskStrategyVersionVo> result = strategyVersionMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskStrategyVersionVo> queryList(RiskStrategyVersionBo bo) {
        return strategyVersionMapper.selectVoList(buildQueryWrapper(bo));
    }

    @Override
    public List<RiskStrategyVersionVo> queryByStrategyId(Long strategyId) {
        return MapstructUtils.convert(strategyVersionMapper.selectByStrategyId(strategyId), RiskStrategyVersionVo.class);
    }

    private LambdaQueryWrapper<RiskStrategyVersion> buildQueryWrapper(RiskStrategyVersionBo bo) {
        return QueryBuilder.lambda(RiskStrategyVersion.class)
            .eqIfPresent(RiskStrategyVersion::getStrategyId, bo.getStrategyId())
            .eqIfText(RiskStrategyVersion::getVersionNo, bo.getVersionNo())
            .eqIfText(RiskStrategyVersion::getVersionStatus, bo.getVersionStatus())
            .orderByDesc(RiskStrategyVersion::getCreateTime)
            .orderByDesc(RiskStrategyVersion::getStrategyVersionId)
            .build();
    }

    @Override
    public RiskStrategyVersionVo createNewVersion(RiskStrategyVersionBo bo) {
        if (bo.getStrategyId() == null || strategyMapper.selectById(bo.getStrategyId()) == null) {
            throw new ServiceException("策略不存在，无法创建版本");
        }
        RiskStrategyVersion candidate = MapstructUtils.convert(bo, RiskStrategyVersion.class);
        if (StringUtils.isBlank(candidate.getDefinitionJson())) {
            throw new ServiceException("策略定义不能为空");
        }
        candidate.setStrategyVersionId(IdWorker.getId());
        candidate.setVersionStatus("DRAFT");
        candidate.setStaticCheckStatus("NOT_RUN");
        candidate.setDependencyCheckStatus("NOT_RUN");
        candidate.setRegressionStatus("NOT_RUN");
        candidate.setArtifactHash("");
        candidate.setRegressionReportHash("");
        candidate.setDiffSummary("");
        candidate.setPublishedTime(null);
        candidate.setRetiredTime(null);
        if (StringUtils.isBlank(candidate.getEngineVersion())) {
            candidate.setEngineVersion("ENGINE-1");
        }
        boolean automaticVersion = StringUtils.isBlank(candidate.getVersionNo());
        for (int attempt = 0; attempt < MAX_VERSION_CONFLICT_RETRIES; attempt++) {
            if (automaticVersion) {
                candidate.setVersionNo(nextVersion(candidate.getStrategyId()));
            }
            try {
                if (strategyVersionMapper.insert(candidate) <= 0) {
                    throw new ServiceException("策略版本保存失败");
                }
                bo.setStrategyVersionId(candidate.getStrategyVersionId());
                bo.setVersionNo(candidate.getVersionNo());
                return MapstructUtils.convert(candidate, RiskStrategyVersionVo.class);
            } catch (DuplicateKeyException exception) {
                RiskStrategyVersion existing = strategyVersionMapper.selectByVersion(candidate.getStrategyId(),
                    candidate.getVersionNo());
                if (existing != null && sameDefinition(existing, candidate)) {
                    bo.setStrategyVersionId(existing.getStrategyVersionId());
                    bo.setVersionNo(existing.getVersionNo());
                    return MapstructUtils.convert(existing, RiskStrategyVersionVo.class);
                }
                if (!automaticVersion) {
                    throw new ServiceException("策略版本号已存在且定义不同: " + candidate.getVersionNo(), exception);
                }
                candidate.setStrategyVersionId(IdWorker.getId());
            }
        }
        throw new ServiceException("并发分配策略版本号失败，请重试");
    }

    @Override
    public Boolean insertByBo(RiskStrategyVersionBo bo) {
        return createNewVersion(bo) != null;
    }

    private String nextVersion(Long strategyId) {
        long maximum = 0;
        for (RiskStrategyVersion version : strategyVersionMapper.selectByStrategyId(strategyId)) {
            String value = version.getVersionNo();
            if (value != null && value.matches("V?\\d+")) {
                maximum = Math.max(maximum, Long.parseLong(value.startsWith("V") ? value.substring(1) : value));
            }
        }
        return "V" + (maximum + 1);
    }

    private boolean sameDefinition(RiskStrategyVersion left, RiskStrategyVersion right) {
        return Objects.equals(left.getStrategyId(), right.getStrategyId())
            && Objects.equals(left.getVersionNo(), right.getVersionNo())
            && Objects.equals(left.getDefinitionJson(), right.getDefinitionJson())
            && Objects.equals(left.getEngineVersion(), right.getEngineVersion())
            && Objects.equals(left.getVariableSetId(), right.getVariableSetId())
            && Objects.equals(left.getVariableSetVersion(), right.getVariableSetVersion());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateByBo(RiskStrategyVersionBo bo) {
        RiskStrategyVersion existing = requireVersion(bo.getStrategyVersionId());
        if (!EDITABLE_STATUSES.contains(existing.getVersionStatus())) {
            throw new ServiceException("已审批、已发布或退役版本不可修改，请复制新草稿");
        }
        if (!Objects.equals(existing.getStrategyId(), bo.getStrategyId())
            || !Objects.equals(existing.getVersionNo(), bo.getVersionNo())) {
            throw new ServiceException("策略归属和版本号不可修改");
        }
        if (StringUtils.isBlank(bo.getDefinitionJson())) {
            throw new ServiceException("策略定义不能为空");
        }
        existing.setDefinitionJson(bo.getDefinitionJson());
        existing.setArtifactUri(bo.getArtifactUri());
        existing.setEngineVersion(StringUtils.isBlank(bo.getEngineVersion()) ? existing.getEngineVersion() : bo.getEngineVersion());
        existing.setVariableSetId(bo.getVariableSetId());
        existing.setVariableSetVersion(bo.getVariableSetVersion());
        existing.setChangeSummary(bo.getChangeSummary());
        existing.setDegradePolicyJson(bo.getDegradePolicyJson());
        existing.setRemark(bo.getRemark());
        resetGates(existing);
        existing.setVersionStatus("DRAFT");
        boolean updated = strategyVersionMapper.updateById(existing) > 0;
        if (updated && decisionArtifactCache != null) {
            decisionArtifactCache.advanceEpoch("strategy-updated:" + existing.getStrategyVersionId());
        }
        return updated;
    }

    private void resetGates(RiskStrategyVersion version) {
        version.setArtifactHash("");
        version.setRegressionReportHash("");
        version.setDiffSummary("");
        version.setStaticCheckStatus("NOT_RUN");
        version.setDependencyCheckStatus("NOT_RUN");
        version.setRegressionStatus("NOT_RUN");
    }

    @Override
    public RiskStrategyVersionVo copyForEdit(Long sourceVersionId, String changeSummary) {
        RiskStrategyVersion source = requireVersion(sourceVersionId);
        String nextVersionNo = nextVersion(source.getStrategyId());
        StrategyDefinition definition = definitionCodec.parse(source.getDefinitionJson());
        StrategyDefinition copiedDefinition = new StrategyDefinition(definition.strategyId(), nextVersionNo,
            definition.entryNodeId(), definition.nodes(), definition.edges(), definition.stages());
        RiskStrategyVersionBo bo = new RiskStrategyVersionBo();
        bo.setStrategyId(source.getStrategyId());
        bo.setVersionNo(nextVersionNo);
        bo.setDefinitionJson(definitionCodec.toJson(copiedDefinition));
        bo.setArtifactUri(source.getArtifactUri());
        bo.setEngineVersion(source.getEngineVersion());
        bo.setVariableSetId(source.getVariableSetId());
        bo.setVariableSetVersion(source.getVariableSetVersion());
        bo.setChangeSummary(changeSummary);
        return createNewVersion(bo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskStrategyVersionVo validateVersion(Long strategyVersionId) {
        RiskStrategyVersion version = requireVersion(strategyVersionId);
        if (!EDITABLE_STATUSES.contains(version.getVersionStatus())) {
            throw new ServiceException("冻结版本不可重新生成节点快照或制品");
        }
        validateDegradePolicy(version.getDegradePolicyJson());
        version.setVersionStatus("VALIDATING");
        CompiledStrategy compiled = compile(version);
        version.setArtifactHash(compiled.artifactHash());
        version.setStaticCheckStatus("PASSED");
        dependencyValidator.validate(compiled, version.getVariableSetId(), version.getVariableSetVersion());
        version.setDependencyCheckStatus("PASSED");
        version.setRegressionStatus("NOT_RUN");
        version.setRegressionReportHash("");
        version.setDiffSummary("");
        strategyNodeService.replaceDraftSnapshot(version, compiled);
        version.setVersionStatus("DRAFT");
        if (strategyVersionMapper.updateById(version) <= 0) {
            throw new ServiceException("策略静态校验结果保存失败");
        }
        advanceEpoch("strategy-validated:" + strategyVersionId);
        return MapstructUtils.convert(version, RiskStrategyVersionVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyRegressionReport runRegression(Long strategyVersionId, List<StrategyRegressionSample> samples,
                                                  BigDecimal allowedDifferenceRate) {
        RiskStrategyVersion version = requireVersion(strategyVersionId);
        if (!EDITABLE_STATUSES.contains(version.getVersionStatus())
            || !"PASSED".equals(version.getStaticCheckStatus())
            || !"PASSED".equals(version.getDependencyCheckStatus())) {
            throw new ServiceException("静态校验和依赖检查通过后才能执行历史样本回归");
        }
        CompiledStrategy compiled = compile(version);
        if (!compiled.artifactHash().equals(version.getArtifactHash())) {
            throw new ServiceException("策略制品已变化，请重新执行静态校验");
        }
        StrategyRegressionReport report = regressionService.regress(compiled, samples, allowedDifferenceRate);
        String reportJson = JsonUtils.toJsonString(report);
        version.setDiffSummary(reportJson);
        version.setRegressionReportHash(EncryptUtils.encryptBySha256(reportJson));
        version.setRegressionStatus(report.passed() ? "PASSED" : "FAILED");
        if (strategyVersionMapper.updateById(version) <= 0) {
            throw new ServiceException("策略回归报告保存失败");
        }
        advanceEpoch("strategy-regressed:" + strategyVersionId);
        return report;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskStrategyVersionVo approve(Long strategyVersionId, String approver, String opinion) {
        if (StringUtils.isBlank(approver)) {
            throw new ServiceException("审批人不能为空");
        }
        RiskStrategyVersion version = requireVersion(strategyVersionId);
        if (FROZEN_STATUSES.contains(version.getVersionStatus())) {
            throw new ServiceException("版本已审批或已发布，不能重复审批");
        }
        RiskStrategy strategy = strategyMapper.selectById(version.getStrategyId());
        CreditFraudStageGuard.assertVersionAllowed(creditFraudStageRequired, strategy, version, "审批");
        CompiledStrategy compiled = assertGatesAndArtifact(version);
        assertVariableQuality(version, compiled);
        version.setVersionStatus("APPROVED");
        if (strategyVersionMapper.updateById(version) <= 0) {
            throw new ServiceException("策略版本审批失败");
        }
        advanceEpoch("strategy-approved:" + strategyVersionId);
        return MapstructUtils.convert(version, RiskStrategyVersionVo.class);
    }

    @Override
    public void assertPublishable(Long strategyVersionId, boolean rollback) {
        RiskStrategyVersion version = requireVersion(strategyVersionId);
        boolean statusAllowed = "APPROVED".equals(version.getVersionStatus())
            || "PUBLISHED".equals(version.getVersionStatus())
            || (rollback && "RETIRED".equals(version.getVersionStatus()));
        if (!statusAllowed) {
            throw new ServiceException("策略版本未经审批，不能发布: " + strategyVersionId);
        }
        RiskStrategy strategy = strategyMapper.selectById(version.getStrategyId());
        CreditFraudStageGuard.assertVersionAllowed(creditFraudStageRequired, strategy, version,
            rollback ? "回滚发布" : "发布");
        CompiledStrategy compiled = assertGatesAndArtifact(version);
        assertVariableQuality(version, compiled);
    }

    private void assertVariableQuality(RiskStrategyVersion version, CompiledStrategy compiled) {
        if (variableQualityPublishGate != null) {
            variableQualityPublishGate.assertPublishable(compiled, version.getVariableSetId(),
                version.getVariableSetVersion());
        }
    }

    @Value("${risk.strategy.credit.fraud-stage-required:false}")
    private boolean creditFraudStageRequired;

    private CompiledStrategy assertGatesAndArtifact(RiskStrategyVersion version) {
        validateDegradePolicy(version.getDegradePolicyJson());
        if (!"PASSED".equals(version.getStaticCheckStatus())
            || !"PASSED".equals(version.getDependencyCheckStatus())
            || !"PASSED".equals(version.getRegressionStatus())) {
            throw new ServiceException("静态校验、依赖检查或历史样本回归未通过，禁止发布");
        }
        CompiledStrategy compiled = compile(version);
        if (!compiled.artifactHash().equals(version.getArtifactHash())) {
            throw new ServiceException("策略制品哈希与审批门禁不一致，禁止发布");
        }
        dependencyValidator.validate(compiled, version.getVariableSetId(), version.getVariableSetVersion());
        return compiled;
    }

    private void validateDegradePolicy(String policyJson) {
        try {
            StrategyDegradePolicy.artifactPath(policyJson);
        } catch (StrategyValidationException exception) {
            throw new ServiceException("策略级降级配置非法: " + exception.getMessage(), exception);
        }
    }

    private CompiledStrategy compile(RiskStrategyVersion version) {
        RiskStrategy strategy = strategyMapper.selectById(version.getStrategyId());
        if (strategy == null) {
            throw new ServiceException("策略主档不存在: " + version.getStrategyId());
        }
        try {
            StrategyDefinition definition = definitionCodec.parse(version.getDefinitionJson());
            if (!strategy.getStrategyCode().equals(definition.strategyId())
                || !version.getVersionNo().equals(definition.version())) {
                throw new StrategyValidationException("策略定义中的编码或版本号与主档不一致");
            }
            return strategyCompiler.compile(definition, this::resolveSubStrategy,
                StrategyCompiler.DEFAULT_MAX_SUB_STRATEGY_DEPTH);
        } catch (StrategyValidationException exception) {
            throw new ServiceException(exception.getMessage(), exception);
        }
    }

    private ResolvedSubStrategy resolveSubStrategy(StrategyNode node) {
        Map<String, Object> configuration = node.configuration();
        if (configuration.get("definition") != null || configuration.get("subStrategy") != null) {
            return null;
        }
        Object configuredVersionId = configuration.get("strategyVersionId") != null
            ? configuration.get("strategyVersionId") : configuration.get("subStrategyVersionId");
        if (configuredVersionId == null || StringUtils.isBlank(configuredVersionId.toString())) {
            throw new StrategyValidationException("子策略节点必须固定引用已发布版本ID: " + node.nodeId());
        }
        Long subVersionId;
        try {
            subVersionId = Long.valueOf(configuredVersionId.toString());
        } catch (NumberFormatException exception) {
            throw new StrategyValidationException("子策略固定版本ID非法: " + configuredVersionId, exception);
        }
        RiskStrategyVersion subVersion = strategyVersionMapper.selectById(subVersionId);
        if (subVersion == null) {
            throw new StrategyValidationException("子策略固定版本不存在: " + subVersionId);
        }
        if (!"PUBLISHED".equals(subVersion.getVersionStatus())) {
            throw new StrategyValidationException("子策略引用的版本未发布: " + subVersionId);
        }
        RiskStrategy subStrategy = strategyMapper.selectById(subVersion.getStrategyId());
        if (subStrategy == null) {
            throw new StrategyValidationException("子策略主档不存在: " + subVersion.getStrategyId());
        }
        try {
            StrategyDefinition subDefinition = definitionCodec.parse(subVersion.getDefinitionJson());
            if (!subStrategy.getStrategyCode().equals(subDefinition.strategyId())
                || !subVersion.getVersionNo().equals(subDefinition.version())) {
                throw new StrategyValidationException("子策略定义编码或版本与主档不一致: " + subVersionId);
            }
            String referenceKey = subStrategy.getStrategyCode() + ":" + subVersion.getVersionNo();
            return new ResolvedSubStrategy(referenceKey, subDefinition);
        } catch (StrategyValidationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new StrategyValidationException("子策略定义解析失败: " + subVersionId, exception);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markPublished(Long strategyVersionId, LocalDateTime publishedTime) {
        RiskStrategyVersion version = requireVersion(strategyVersionId);
        if (!FROZEN_STATUSES.contains(version.getVersionStatus())) {
            throw new ServiceException("未审批版本不能标记为已发布");
        }
        if (version.getPublishedTime() == null) {
            version.setPublishedTime(publishedTime);
        }
        version.setVersionStatus("PUBLISHED");
        if (strategyVersionMapper.updateById(version) <= 0) {
            throw new ServiceException("策略版本发布状态保存失败");
        }
        advanceEpoch("strategy-published:" + strategyVersionId);
    }

    @Override
    public CompiledStrategy getCompiledStrategy(Long strategyVersionId) {
        if (decisionArtifactCache != null) {
            CompiledStrategySnapshot snapshot = decisionArtifactCache.getOrLoad(
                RiskDecisionArtifactCache.Kind.STRATEGY, String.valueOf(strategyVersionId),
                CompiledStrategySnapshot.class,
                (payload, artifactHash) -> {
                    if (!artifactHash.equals(payload.artifactHash())) {
                        throw new ServiceException("共享策略制品哈希不一致: " + strategyVersionId);
                    }
                    strategyCompiler.restore(payload);
                },
                () -> buildStrategyArtifact(strategyVersionId));
            return strategyCompiler.restore(snapshot);
        }
        return strategyCompiler.restore(buildStrategyArtifact(strategyVersionId).payload());
    }

    private BuiltArtifact<CompiledStrategySnapshot> buildStrategyArtifact(Long strategyVersionId) {
        RiskStrategyVersion version = requireVersion(strategyVersionId);
        CompiledStrategy compiled = compile(version);
        if (FROZEN_STATUSES.contains(version.getVersionStatus())
            && !compiled.artifactHash().equals(version.getArtifactHash())) {
            throw new ServiceException("已冻结策略制品哈希不一致: " + strategyVersionId);
        }
        return new BuiltArtifact<>(compiled.artifactHash(), compiled.snapshot());
    }

    private void advanceEpoch(String reason) {
        if (decisionArtifactCache != null) {
            decisionArtifactCache.advanceEpoch(reason);
        }
    }

    private RiskStrategyVersion requireVersion(Long strategyVersionId) {
        RiskStrategyVersion version = strategyVersionId == null ? null : strategyVersionMapper.selectById(strategyVersionId);
        if (version == null) {
            throw new ServiceException("策略版本不存在: " + strategyVersionId);
        }
        return version;
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new ServiceException("策略历史版本不允许删除");
    }
}
