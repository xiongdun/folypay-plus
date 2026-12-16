package com.folypay.risk.core.variable;

import com.folypay.risk.enums.VariableSource;

import java.util.Map;

/**
 * 从请求固定快照解析上下文变量。
 */
public final class ContextVariableResolver implements VariableResolver {

    @Override
    public VariableSource source() {
        return VariableSource.CONTEXT;
    }

    @Override
    public ResolvedVariable resolve(VariableDefinition definition, VariableResolutionContext context,
                                    Map<String, ResolvedVariable> resolved) {
        return ResolvedVariable.from(definition, context.contextValues().get(definition.variableCode()));
    }
}
