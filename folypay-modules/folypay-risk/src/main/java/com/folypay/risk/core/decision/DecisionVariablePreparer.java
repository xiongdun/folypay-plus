package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.config.properties.RiskLatencyProperties;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache.BuiltArtifact;
import com.folypay.risk.core.model.ModelExecutor;
import com.folypay.risk.core.model.OnlineModelArtifact;
import com.folypay.risk.core.variable.ContextVariableResolver;
import com.folypay.risk.core.variable.DerivedExpression;
import com.folypay.risk.core.variable.DerivedExpressionParser;
import com.folypay.risk.core.variable.DerivedVariableResolver;
import com.folypay.risk.core.variable.ExternalVariableProvider;
import com.folypay.risk.core.variable.ExternalVariableResolver;
import com.folypay.risk.core.variable.ModelVariableDefinition;
import com.folypay.risk.core.variable.ModelVariableResolver;
import com.folypay.risk.core.variable.OfflineVariableRepository;
import com.folypay.risk.core.variable.OfflineVariableResolver;
import com.folypay.risk.core.variable.RedisVariableResolver;
import com.folypay.risk.core.variable.ResolvedVariable;
import com.folypay.risk.core.variable.VariableDefinition;
import com.folypay.risk.core.variable.VariableResolutionContext;
import com.folypay.risk.core.variable.VariableResolutionEngine;
import com.folypay.risk.core.variable.VariableResolutionResult;
import com.folypay.risk.core.variable.VariableResolver;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.IRiskModelVersionService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 按发布版本冻结的变量集执行真实变量解析器，未声明的请求字段不会进入策略输入。
 */
@Component
@RequiredArgsConstructor
public class DecisionVariablePreparer {

    private final RiskVariableSetMapper variableSetMapper;
    private final RiskVariableSetItemMapper variableSetItemMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final IRiskModelVersionService modelVersionService;
    private final JsonMapper jsonMapper;
    private final List<ModelExecutor> modelExecutors;
    private final ObjectProvider<ExternalVariableProvider> externalVariableProvider;
    private final ObjectProvider<OfflineVariableRepository> offlineVariableRepository;
    private volatile VariableResolutionEngine resolutionEngine;
    private final Cache<Long, ParsedVariable> parsedVariableCache = Caffeine.newBuilder()
        .maximumSize(2048)
        .expireAfterWrite(java.time.Duration.ofMinutes(5))
        .build();

    @Autowired(required = false)
    private RiskLatencyProperties latencyProperties;

    @Autowired(required = false)
    private RiskDecisionArtifactCache decisionArtifactCache;

    /**
     * 加载冻结变量定义并按依赖顺序执行上下文、派生、外部、Redis、离线和模型变量解析。
     *
     * @param context 已完成发布路由的决策上下文
     * @return 仅包含冻结变量集声明字段的独立变量集合
     */
    public Map<String, Object> prepare(DecisionContext context) {
        if (context.getVersion() == null || context.getDecision().getVariableSetId() == null) {
            throw new ServiceException("发布路由未固定变量集，禁止透传请求快照执行策略");
        }
        Long variableSetId = context.getDecision().getVariableSetId();
        String expectedVersion = context.getVersion().variableSetVersion();
        DecisionVariablePlan plan = loadPlan(variableSetId, expectedVersion);
        Map<Long, DecisionVariablePlan.Version> versions = new LinkedHashMap<>();
        plan.versions().forEach(version -> versions.put(version.variableVersionId(), version));
        List<VariableDefinition> definitions = plan.items().stream().map(item -> definition(item,
            versions.get(item.variableVersionId()), context)).toList();
        VariableResolutionEngine variableEngine = engine();
        VariableResolutionContext resolutionContext = resolutionContext(context);
        VariableResolutionResult result = latencyProperties != null && latencyProperties.isParallelDataSourcesEnabled()
            ? variableEngine.resolveParallel(definitions, resolutionContext, latencyProperties.getParallelMaxThreads())
            : variableEngine.resolve(definitions, resolutionContext);
        Map<String, Object> variables = new LinkedHashMap<>();
        Map<String, ResolvedVariable> resolvedVariables = new LinkedHashMap<>();
        Map<String, DecisionVariablePlan.Item> itemsByCode = new LinkedHashMap<>();
        plan.items().forEach(item -> itemsByCode.put(item.variableCode(), item));
        for (String code : result.executionOrder()) {
            ResolvedVariable resolved = result.values().get(code);
            resolvedVariables.put(code, resolved);
            variables.put(code, resolved.value());
            applyMissingPolicy(context, itemsByCode.get(code), resolved);
        }
        context.setResolvedVariables(resolvedVariables);
        return variables;
    }

    /**
     * 预加载并校验指定冻结变量集，供实例启动预热和就绪门禁调用。
     *
     * @param variableSetId 变量集ID
     * @param expectedVersion 冻结变量集版本
     */
    public void warm(Long variableSetId, String expectedVersion) {
        loadPlan(variableSetId, expectedVersion);
    }

    private DecisionVariablePlan loadPlan(Long variableSetId, String expectedVersion) {
        if (decisionArtifactCache == null) {
            return buildVariablePlan(variableSetId, expectedVersion).payload();
        }
        return decisionArtifactCache.getOrLoad(RiskDecisionArtifactCache.Kind.VARIABLE_PLAN,
            variableSetId + ":" + expectedVersion, DecisionVariablePlan.class,
            (payload, artifactHash) -> {
                if (!Objects.equals(payload.variableSetId(), variableSetId)
                    || !Objects.equals(payload.variableSetVersion(), expectedVersion)
                    || !artifactHash.equals(payload.artifactHash())
                    || !artifactHash.equals(payload.computeArtifactHash(jsonMapper))) {
                    throw new ServiceException("共享变量执行计划哈希或冻结身份不一致: " + variableSetId);
                }
                assertPlanGates(payload);
            },
            () -> buildVariablePlan(variableSetId, expectedVersion));
    }

    private BuiltArtifact<DecisionVariablePlan> buildVariablePlan(Long variableSetId, String expectedVersion) {
        RiskVariableSet variableSet = variableSetMapper.selectById(variableSetId);
        if (variableSet == null || !"PUBLISHED".equals(variableSet.getVersionStatus())
            || !Objects.equals(variableSet.getVersionNo(), expectedVersion)) {
            throw new ServiceException("冻结变量集不存在、未发布或版本不一致: " + variableSetId);
        }
        List<RiskVariableSetItem> items = variableSetItemMapper.selectBySetId(variableSetId);
        if (items.isEmpty()) {
            throw new ServiceException("冻结变量集没有变量定义: " + variableSetId);
        }
        Map<Long, RiskVariableVersion> versions = loadVersions(items);
        for (RiskVariableSetItem item : items) {
            RiskVariableVersion version = versions.get(item.getVariableVersionId());
            if (version == null || !"PUBLISHED".equals(version.getVersionStatus())
                || !Objects.equals(version.getVersionNo(), item.getVariableVersion())) {
                throw new ServiceException("变量版本未发布或与冻结变量集不一致: " + item.getVariableCode());
            }
        }
        List<DecisionVariablePlan.Item> planItems = items.stream().map(item -> new DecisionVariablePlan.Item(
            item.getVariableCode(), item.getVariableVersionId(), item.getVariableVersion(),
            item.getRequiredFlag(), item.getMissingPolicy())).toList();
        List<DecisionVariablePlan.Version> planVersions = versions.values().stream()
            .sorted(Comparator.comparing(RiskVariableVersion::getVariableVersionId))
            .map(version -> new DecisionVariablePlan.Version(version.getVariableVersionId(), version.getVersionNo(),
                version.getSourceType(), version.getSourceCode(), version.getDataType(), version.getCalcLogic(),
                version.getVersionStatus(), version.getEffectiveTime(), version.getExpireTime()))
            .toList();
        DecisionVariablePlan unsigned = new DecisionVariablePlan(variableSetId, expectedVersion, "",
            planItems, planVersions);
        String artifactHash = unsigned.computeArtifactHash(jsonMapper);
        DecisionVariablePlan plan = new DecisionVariablePlan(variableSetId, expectedVersion, artifactHash,
            planItems, planVersions);
        return new BuiltArtifact<>(artifactHash, plan);
    }

    private void assertPlanGates(DecisionVariablePlan plan) {
        if (plan.items().isEmpty()) {
            throw new ServiceException("共享变量执行计划没有变量定义: " + plan.variableSetId());
        }
        Map<Long, DecisionVariablePlan.Version> versions = new LinkedHashMap<>();
        plan.versions().forEach(version -> versions.put(version.variableVersionId(), version));
        for (DecisionVariablePlan.Item item : plan.items()) {
            DecisionVariablePlan.Version version = versions.get(item.variableVersionId());
            if (version == null || !"PUBLISHED".equals(version.versionStatus())
                || !Objects.equals(version.versionNo(), item.variableVersion())) {
                throw new ServiceException("变量版本未发布或与冻结变量集不一致: " + item.variableCode());
            }
        }
    }

    private Map<Long, RiskVariableVersion> loadVersions(List<RiskVariableSetItem> items) {
        List<Long> ids = items.stream().map(RiskVariableSetItem::getVariableVersionId)
            .filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<RiskVariableVersion> versions = variableVersionMapper.selectByIds(ids);
        Map<Long, RiskVariableVersion> byId = new LinkedHashMap<>();
        if (versions != null) {
            versions.forEach(version -> byId.put(version.getVariableVersionId(), version));
        }
        return byId;
    }

    private VariableDefinition definition(DecisionVariablePlan.Item item, DecisionVariablePlan.Version version,
                                          DecisionContext context) {
        if (version == null || !"PUBLISHED".equals(version.versionStatus())
            || !Objects.equals(version.versionNo(), item.variableVersion())
            || !effectiveAt(version, context.getDecision().getDecisionTime())) {
            throw new ServiceException("变量版本未发布、已失效或与冻结变量集不一致: " + item.variableCode());
        }
        ParsedVariable parsed = parsedVariableCache.get(version.variableVersionId(),
            ignored -> parseVariable(version));
        ModelVariableDefinition model = parsed.source() == VariableSource.MODEL
            ? model(parsed.modelVersionId(), parsed.output()) : null;
        return new VariableDefinition(item.variableCode(), version.dataType(), parsed.source(), version.sourceCode(),
            version.versionNo(), parsed.dependencies(), parsed.expression(), model, parsed.sourceField());
    }

    private ParsedVariable parseVariable(DecisionVariablePlan.Version version) {
        Map<String, Object> logic = parseLogic(version.calcLogic());
        VariableSource source = VariableSource.valueOf(version.sourceType());
        DerivedExpression expression = source == VariableSource.DERIVED ? derivedExpression(logic) : null;
        Long modelVersionId = source == VariableSource.MODEL ? longValue(logic.get("modelVersionId")) : null;
        String output = Objects.toString(logic.get("output"), "SCORE");
        String sourceField = logic.get("sourceField") == null ? null : String.valueOf(logic.get("sourceField"));
        return new ParsedVariable(source, strings(logic.get("dependencies")), expression, modelVersionId,
            output, sourceField);
    }

    private boolean effectiveAt(DecisionVariablePlan.Version version, LocalDateTime decisionTime) {
        return (version.effectiveTime() == null || !version.effectiveTime().isAfter(decisionTime))
            && (version.expireTime() == null || version.expireTime().isAfter(decisionTime));
    }

    private VariableResolutionContext resolutionContext(DecisionContext context) {
        Instant decisionTime = instant(context.getDecision().getDecisionTime());
        Instant availableTime = instant(context.getDecision().getRequestTime());
        Map<String, VariableSnapshot> snapshots = new LinkedHashMap<>();
        context.getRequest().getContextSnapshot().forEach((code, value) -> snapshots.put(code,
            value == null ? VariableSnapshot.missing(MissingReason.NOT_COLLECTED)
                : VariableSnapshot.present(value, decisionTime, availableTime)));
        return new VariableResolutionContext(decisionTime, String.valueOf(context.getDecision().getCustomerId()),
            context.getVersion().offlineDataVersion(), snapshots);
    }

    private Instant instant(LocalDateTime value) {
        return value.atZone(ZoneId.systemDefault()).toInstant();
    }

    private void applyMissingPolicy(DecisionContext context, DecisionVariablePlan.Item item, ResolvedVariable resolved) {
        if (!resolved.missing() || !"Y".equals(item.requiredFlag())) {
            return;
        }
        String policy = StringUtils.isNotBlank(item.missingPolicy()) ? item.missingPolicy() : "FAIL";
        switch (policy) {
            case "CONTINUE" -> {
                return;
            }
            case "MANUAL" -> {
                context.setVariableResolutionOutcome(DecisionOutcome.MANUAL);
                context.setVariableResolutionReason("REQUIRED_VARIABLE_MISSING:" + item.variableCode());
                return;
            }
            case "WAITING_DATA" -> {
                context.setVariableResolutionOutcome(DecisionOutcome.WAITING_DATA);
                context.setVariableResolutionReason("REQUIRED_VARIABLE_MISSING:" + item.variableCode());
                return;
            }
            default -> throw new ServiceException("必要变量缺失且未批准可继续的缺失路径: " + item.variableCode()
                + ", reason=" + resolved.missingReason());
        }
    }

    private ModelVariableDefinition model(Long modelVersionId, String output) {
        if (modelVersionId == null) {
            throw new ServiceException("模型变量缺少固定模型版本ID");
        }
        OnlineModelArtifact artifact = modelVersionService.loadOnline(modelVersionId);
        return new ModelVariableDefinition(artifact.metadata(), artifact.artifactContent(), output);
    }

    private Map<String, Object> parseLogic(String calcLogic) {
        if (StringUtils.isBlank(calcLogic)) {
            return Map.of();
        }
        try {
            return jsonMapper.readValue(calcLogic, new TypeReference<>() {
            });
        } catch (RuntimeException exception) {
            throw new ServiceException("变量计算口径不是合法JSON对象", exception);
        }
    }

    private DerivedExpression derivedExpression(Map<String, Object> logic) {
        try {
            return DerivedExpressionParser.parseLogic(logic);
        } catch (RuntimeException exception) {
            throw new ServiceException("派生表达式非法: " + exception.getMessage(), exception);
        }
    }

    private List<String> strings(Object value) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new ServiceException("变量dependencies必须为数组");
        }
        return list.stream().map(Object::toString).toList();
    }

    private Long longValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(value.toString());
    }

    private VariableResolutionEngine engine() {
        VariableResolutionEngine current = resolutionEngine;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            if (resolutionEngine == null) {
                List<VariableResolver> resolvers = new ArrayList<>();
                resolvers.add(new ContextVariableResolver());
                resolvers.add(new DerivedVariableResolver());
                resolvers.add(new RedisVariableResolver());
                resolvers.add(new ModelVariableResolver(modelExecutors));
                ExternalVariableProvider external = externalVariableProvider.getIfAvailable();
                if (external != null) {
                    resolvers.add(new ExternalVariableResolver(external));
                }
                OfflineVariableRepository offline = offlineVariableRepository.getIfAvailable();
                if (offline != null) {
                    resolvers.add(new OfflineVariableResolver(offline));
                }
                resolutionEngine = new VariableResolutionEngine(resolvers);
            }
            return resolutionEngine;
        }
    }

    private record ParsedVariable(VariableSource source, List<String> dependencies, DerivedExpression expression,
                                  Long modelVersionId, String output, String sourceField) {
    }
}
