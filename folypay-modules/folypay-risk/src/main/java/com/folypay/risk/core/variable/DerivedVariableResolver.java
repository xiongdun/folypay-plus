package com.folypay.risk.core.variable;

import com.folypay.risk.enums.VariableSource;

import java.math.BigDecimal;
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
            ResolvedVariable value = resolved.get(dependency);
            if (value == null) {
                throw new VariableResolutionException("派生依赖尚未解析: " + dependency);
            }
            if (value.missing()) {
                return ResolvedVariable.missing(definition, value.missingReason(), value.eventTime(),
                    value.availableTime());
            }
        }
        BigDecimal value = definition.expression().evaluate(resolved);
        Instant eventTime = definition.dependencies().stream().map(resolved::get)
            .map(ResolvedVariable::eventTime).filter(java.util.Objects::nonNull)
            .max(Instant::compareTo).orElse(context.decisionTime());
        Instant availableTime = definition.dependencies().stream().map(resolved::get)
            .map(ResolvedVariable::availableTime).filter(java.util.Objects::nonNull)
            .max(Instant::compareTo).orElse(context.decisionTime());
        return ResolvedVariable.from(definition, VariableSnapshot.present(value, eventTime, availableTime));
    }
}
