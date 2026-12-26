package com.folypay.risk.core.variable;

import com.folypay.risk.enums.VariableSource;

import java.time.Instant;
import java.util.Map;

/**
 * 只执行结构化表达式，不解析 SQL、SpEL 或任意脚本。
 */
public final class DerivedVariableResolver implements VariableResolver {

    @Override
    public VariableSource source() {
        return VariableSource.DERIVED;
    }

    @Override
    public ResolvedVariable resolve(VariableDefinition definition, VariableResolutionContext context,
                                    Map<String, ResolvedVariable> resolved) {
        for (String dependency : definition.dependencies()) {
            if (!resolved.containsKey(dependency)) {
                throw new VariableResolutionException("派生依赖尚未解析: " + dependency);
            }
        }
        Object value = definition.expression().evaluate(resolved);
        Instant eventTime = definition.dependencies().stream().map(resolved::get)
            .map(ResolvedVariable::eventTime).filter(java.util.Objects::nonNull)
            .max(Instant::compareTo).orElse(context.decisionTime());
        Instant availableTime = definition.dependencies().stream().map(resolved::get)
            .map(ResolvedVariable::availableTime).filter(java.util.Objects::nonNull)
            .max(Instant::compareTo).orElse(context.decisionTime());
        if (value == null) {
            ResolvedVariable missing = definition.dependencies().stream().map(resolved::get)
                .filter(ResolvedVariable::missing).findFirst().orElse(null);
            return ResolvedVariable.missing(definition,
                missing == null ? com.folypay.risk.enums.MissingReason.NOT_COLLECTED : missing.missingReason(),
                missing == null ? eventTime : missing.eventTime(),
                missing == null ? availableTime : missing.availableTime());
        }
        return ResolvedVariable.from(definition, VariableSnapshot.present(value, eventTime, availableTime));
    }
}
