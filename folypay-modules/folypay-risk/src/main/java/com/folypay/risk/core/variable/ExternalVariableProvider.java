package com.folypay.risk.core.variable;

/**
 * 外部变量访问端口，由受治理的数据源网关适配器实现。
 */
@FunctionalInterface
public interface ExternalVariableProvider {

    VariableSnapshot fetch(VariableDefinition definition, VariableResolutionContext context);
}
