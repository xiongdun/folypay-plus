package com.folypay.risk.core.variable;

import com.folypay.risk.enums.VariableSource;

import java.util.Map;

/**
 * 六类变量来源的统一解析器 SPI。
 */
public interface VariableResolver {

    VariableSource source();

    ResolvedVariable resolve(VariableDefinition definition, VariableResolutionContext context,
                             Map<String, ResolvedVariable> resolved);
}
