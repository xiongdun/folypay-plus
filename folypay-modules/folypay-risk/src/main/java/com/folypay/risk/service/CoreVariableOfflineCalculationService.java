package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.variable.CoreVariableCatalog;
import com.folypay.risk.core.variable.CoreVariableCatalog.CoreVariableDefinition;
import com.folypay.risk.core.variable.CoreVariableOfflineResult;
import com.folypay.risk.core.variable.DerivedExpression;
import com.folypay.risk.core.variable.DerivedExpressionParser;
import com.folypay.risk.core.variable.FeatureWindowCalculator;
import com.folypay.risk.core.variable.FeatureWindowResult;
import com.folypay.risk.core.variable.FeatureWindowSpec;
import com.folypay.risk.core.variable.ResolvedVariable;
import com.folypay.risk.domain.RiskFeatureFact;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 首批核心变量离线计算：窗口变量复用与在线一致的 FeatureWindowCalculator，
 * 派生变量通过受控函数树按依赖递归求值；外部变量不参与离线计算并返回 NOT_APPLICABLE。
 */
@Service
@RequiredArgsConstructor
public class CoreVariableOfflineCalculationService {

    private final FeatureWindowCalculator windowCalculator;
    private final JsonMapper jsonMapper;

    /** 计算指定核心变量在观察时点的离线结果。 */
    public CoreVariableOfflineResult calculate(String variableCode, List<RiskFeatureFact> facts,
                                               Map<String, BigDecimal> contextValues,
                                               LocalDateTime observationTime) {
        if (observationTime == null) {
            throw new ServiceException("核心变量离线计算缺少观察时点");
        }
        CoreVariableDefinition definition = CoreVariableCatalog.definition(variableCode);
        return evaluate(definition, facts == null ? List.of() : facts,
            contextValues == null ? Map.of() : contextValues, observationTime, new HashSet<>());
    }

    private CoreVariableOfflineResult evaluate(CoreVariableDefinition definition, List<RiskFeatureFact> facts,
                                               Map<String, BigDecimal> contextValues, LocalDateTime observationTime,
                                               Set<String> visiting) {
        if (!visiting.add(definition.variableCode())) {
            throw new ServiceException("核心变量离线依赖存在循环: " + definition.variableCode());
        }
        try {
            return switch (definition.sourceType()) {
                case "OFFLINE" -> windowResult(definition, facts, observationTime);
                case "DERIVED" -> derivedResult(definition, facts, contextValues, observationTime, visiting);
                case "CONTEXT" -> contextResult(definition, contextValues, observationTime);
                default -> unsupported(definition, observationTime);
            };
        } finally {
            visiting.remove(definition.variableCode());
        }
    }

    private CoreVariableOfflineResult windowResult(CoreVariableDefinition definition, List<RiskFeatureFact> facts,
                                                   LocalDateTime observationTime) {
        FeatureWindowSpec base = definition.windowSpec();
        if (base == null) {
            throw new ServiceException("窗口变量缺少窗口配置: " + definition.variableCode());
        }
        FeatureWindowSpec spec = new FeatureWindowSpec(base.variableCode(), CoreVariableCatalog.INITIAL_VERSION,
            base.factType(), base.statistic(), base.window(), base.baselineWindow(), base.trendBuckets());
        FeatureWindowResult result = windowCalculator.calculate(spec, facts, observationTime);
        BigDecimal value = result.value();
        return new CoreVariableOfflineResult(definition.variableCode(), CoreVariableCatalog.INITIAL_VERSION, value,
            result.count(), result.avgPerDay(), result.baselineValue(), result.deviationRate(), result.trend(),
            result.stability(), result.windowStart(), result.windowEnd(),
            value == null ? "MISSING" : "NORMAL", value == null ? MissingReason.NOT_COLLECTED.name() : "NONE");
    }

    private CoreVariableOfflineResult derivedResult(CoreVariableDefinition definition, List<RiskFeatureFact> facts,
                                                    Map<String, BigDecimal> contextValues,
                                                    LocalDateTime observationTime, Set<String> visiting) {
        Map<String, ResolvedVariable> resolved = new LinkedHashMap<>();
        MissingReason firstMissing = null;
        Instant instant = observationTime.toInstant(ZoneOffset.UTC);
        for (String dependency : definition.dependencies()) {
            CoreVariableDefinition dependencyDefinition = CoreVariableCatalog.definition(dependency);
            CoreVariableOfflineResult dependencyResult = evaluate(dependencyDefinition, facts, contextValues,
                observationTime, visiting);
            boolean missing = dependencyResult.value() == null;
            if (missing && firstMissing == null) {
                firstMissing = MissingReason.valueOf(dependencyResult.missingReason());
            }
            resolved.put(dependency, new ResolvedVariable(dependency, dependencyResult.value(),
                dependencyDefinition.dataType(), sourceOf(dependencyDefinition.sourceType()),
                dependencyDefinition.sourceCode(), instant, instant, CoreVariableCatalog.INITIAL_VERSION,
                missing ? MissingReason.NOT_COLLECTED : MissingReason.NONE));
        }
        if (firstMissing != null) {
            return new CoreVariableOfflineResult(definition.variableCode(), CoreVariableCatalog.INITIAL_VERSION,
                null, 0, null, null, null, null, null, null, null, "MISSING", firstMissing.name());
        }
        Object evaluated;
        try {
            Map<String, Object> logic = jsonMapper.readValue(definition.calcLogic(), new TypeReference<>() {
            });
            DerivedExpression expression = DerivedExpressionParser.parseLogic(logic);
            evaluated = expression.evaluate(resolved);
        } catch (ServiceException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ServiceException("核心派生变量计算失败: " + definition.variableCode() + " -> "
                + exception.getMessage(), exception);
        }
        Object value = evaluated instanceof BigDecimal ? evaluated
            : evaluated == null ? null : new BigDecimal(evaluated.toString());
        return new CoreVariableOfflineResult(definition.variableCode(), CoreVariableCatalog.INITIAL_VERSION, value,
            0, null, null, null, null, null, null, null,
            value == null ? "MISSING" : "NORMAL", value == null ? MissingReason.NOT_COLLECTED.name() : "NONE");
    }

    private CoreVariableOfflineResult contextResult(CoreVariableDefinition definition,
                                                    Map<String, BigDecimal> contextValues,
                                                    LocalDateTime observationTime) {
        BigDecimal value = contextValues.get(definition.variableCode());
        return new CoreVariableOfflineResult(definition.variableCode(), CoreVariableCatalog.INITIAL_VERSION, value,
            0, null, null, null, null, null, null, null,
            value == null ? "MISSING" : "NORMAL", value == null ? MissingReason.NOT_COLLECTED.name() : "NONE");
    }

    private CoreVariableOfflineResult unsupported(CoreVariableDefinition definition, LocalDateTime observationTime) {
        return new CoreVariableOfflineResult(definition.variableCode(), CoreVariableCatalog.INITIAL_VERSION, null,
            0, null, null, null, null, null, null, null, "MISSING", MissingReason.NOT_APPLICABLE.name());
    }

    private VariableSource sourceOf(String sourceType) {
        return switch (sourceType) {
            case "OFFLINE" -> VariableSource.OFFLINE;
            case "DERIVED" -> VariableSource.DERIVED;
            case "EXTERNAL" -> VariableSource.EXTERNAL;
            case "REDIS" -> VariableSource.REDIS;
            case "MODEL" -> VariableSource.MODEL;
            default -> VariableSource.CONTEXT;
        };
    }
}
