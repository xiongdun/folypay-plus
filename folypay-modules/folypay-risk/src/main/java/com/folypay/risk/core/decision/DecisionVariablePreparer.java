package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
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
import com.folypay.risk.config.properties.RiskLatencyProperties;
import com.folypay.risk.enums.VariableSource;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.IRiskModelVersionService;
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

    @Autowired(required = false)
    private RiskLatencyProperties latencyProperties;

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
        RiskVariableSet variableSet = variableSetMapper.selectById(variableSetId);
        if (variableSet == null || !"PUBLISHED".equals(variableSet.getVersionStatus())
            || !Objects.equals(variableSet.getVersionNo(), context.getVersion().variableSetVersion())) {
            throw new ServiceException("冻结变量集不存在、未发布或版本不一致: " + variableSetId);
        }
        List<RiskVariableSetItem> items = variableSetItemMapper.selectBySetId(variableSetId);
        if (items.isEmpty()) {
            throw new ServiceException("冻结变量集没有变量定义: " + variableSetId);
        }
        List<VariableDefinition> definitions = items.stream().map(item -> definition(item, context)).toList();
        VariableResolutionEngine variableEngine = engine();
        VariableResolutionContext resolutionContext = resolutionContext(context);
        VariableResolutionResult result = latencyProperties != null && latencyProperties.isParallelDataSourcesEnabled()
            ? variableEngine.resolveParallel(definitions, resolutionContext, latencyProperties.getParallelMaxThreads())
            : variableEngine.resolve(definitions, resolutionContext);
        Map<String, Object> variables = new LinkedHashMap<>();
        Map<String, ResolvedVariable> resolvedVariables = new LinkedHashMap<>();
        Map<String, RiskVariableSetItem> itemsByCode = new LinkedHashMap<>();
        items.forEach(item -> itemsByCode.put(item.getVariableCode(), item));
        for (String code : result.executionOrder()) {
            ResolvedVariable resolved = result.values().get(code);
            resolvedVariables.put(code, resolved);
            variables.put(code, resolved.value());
            applyMissingPolicy(context, itemsByCode.get(code), resolved);
        }
        context.setResolvedVariables(resolvedVariables);
        return variables;
    }

    private VariableDefinition definition(RiskVariableSetItem item, DecisionContext context) {
        RiskVariableVersion version = variableVersionMapper.selectById(item.getVariableVersionId());
        if (version == null || !"PUBLISHED".equals(version.getVersionStatus())
            || !Objects.equals(version.getVersionNo(), item.getVariableVersion())
            || !effectiveAt(version, context.getDecision().getDecisionTime())) {
            throw new ServiceException("变量版本未发布、已失效或与冻结变量集不一致: " + item.getVariableCode());
        }
        Map<String, Object> logic = parseLogic(version.getCalcLogic());
        List<String> dependencies = strings(logic.get("dependencies"));
        VariableSource source = VariableSource.valueOf(version.getSourceType());
        DerivedExpression expression = source == VariableSource.DERIVED
            ? derivedExpression(logic) : null;
        ModelVariableDefinition model = source == VariableSource.MODEL
            ? model(logic, context) : null;
        String sourceField = logic.get("sourceField") == null ? null : String.valueOf(logic.get("sourceField"));
        return new VariableDefinition(item.getVariableCode(), version.getDataType(), source, version.getSourceCode(),
            version.getVersionNo(), dependencies, expression, model, sourceField);
    }

    private boolean effectiveAt(RiskVariableVersion version, LocalDateTime decisionTime) {
        return (version.getEffectiveTime() == null || !version.getEffectiveTime().isAfter(decisionTime))
            && (version.getExpireTime() == null || version.getExpireTime().isAfter(decisionTime));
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

    private void applyMissingPolicy(DecisionContext context, RiskVariableSetItem item, ResolvedVariable resolved) {
        if (!resolved.missing() || !"Y".equals(item.getRequiredFlag())) {
            return;
        }
        String policy = StringUtils.isNotBlank(item.getMissingPolicy()) ? item.getMissingPolicy() : "FAIL";
        switch (policy) {
            case "CONTINUE" -> {
                return;
            }
            case "MANUAL" -> {
                context.setVariableResolutionOutcome(DecisionOutcome.MANUAL);
                context.setVariableResolutionReason("REQUIRED_VARIABLE_MISSING:" + item.getVariableCode());
                return;
            }
            case "WAITING_DATA" -> {
                context.setVariableResolutionOutcome(DecisionOutcome.WAITING_DATA);
                context.setVariableResolutionReason("REQUIRED_VARIABLE_MISSING:" + item.getVariableCode());
                return;
            }
            default -> throw new ServiceException("必要变量缺失且未批准可继续的缺失路径: " + item.getVariableCode()
                + ", reason=" + resolved.missingReason());
        }
    }

    private ModelVariableDefinition model(Map<String, Object> logic, DecisionContext context) {
        Long modelVersionId = longValue(logic.get("modelVersionId"));
        if (modelVersionId == null) {
            throw new ServiceException("模型变量缺少固定模型版本ID");
        }
        OnlineModelArtifact artifact = modelVersionService.loadOnline(modelVersionId);
        String output = Objects.toString(logic.get("output"), "SCORE");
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
}
