package com.folypay.risk.core.variable;

import com.folypay.risk.core.model.ModelExecutionRequest;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelExecutor;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 模型变量只通过既有 ModelExecutor SPI 执行。
 */
public final class ModelVariableResolver implements VariableResolver {

    private final List<ModelExecutor> executors;

    public ModelVariableResolver(Collection<ModelExecutor> executors) {
        this.executors = List.copyOf(Objects.requireNonNull(executors, "模型执行器集合不能为空"));
    }

    @Override
    public VariableSource source() {
        return VariableSource.MODEL;
    }

    @Override
    public ResolvedVariable resolve(VariableDefinition definition, VariableResolutionContext context,
                                    Map<String, ResolvedVariable> resolved) {
        Map<String, Object> inputs = new LinkedHashMap<>();
        for (String dependency : definition.dependencies()) {
            ResolvedVariable variable = resolved.get(dependency);
            if (variable == null) {
                throw new VariableResolutionException("模型依赖尚未解析: " + dependency);
            }
            if (variable.missing()) {
                return ResolvedVariable.missing(definition, variable.missingReason(), variable.eventTime(),
                    variable.availableTime());
            }
            inputs.put(dependency, variable.value());
        }
        try {
            ModelVariableDefinition model = definition.model();
            ModelExecutor executor = executors.stream()
                .filter(candidate -> candidate.supportedModelType().equalsIgnoreCase(model.metadata().modelType()))
                .findFirst().orElseThrow(() -> new VariableResolutionException(
                    "没有匹配的模型执行器: " + model.metadata().modelType()));
            ModelExecutionResult result = executor.execute(new ModelExecutionRequest(model.metadata(),
                model.artifactContent(), inputs));
            Object value = "SCORE".equals(model.output()) ? result.score() : result.grade();
            Instant eventTime = definition.dependencies().stream().map(resolved::get)
                .map(ResolvedVariable::eventTime).filter(Objects::nonNull)
                .max(Instant::compareTo).orElse(context.decisionTime());
            return ResolvedVariable.from(definition,
                VariableSnapshot.present(value, eventTime, context.decisionTime()));
        } catch (VariableResolutionException exception) {
            return ResolvedVariable.missing(definition, exception.getMissingReason(), null, context.decisionTime());
        } catch (RuntimeException exception) {
            return ResolvedVariable.missing(definition, MissingReason.FETCH_ERROR, null, context.decisionTime());
        }
    }
}
