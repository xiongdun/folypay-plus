package com.folypay.risk.core.variable;

import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;

import java.util.Map;
import java.util.Objects;

/**
 * 通过外部变量端口取数并保留授权、超时和获取失败语义。
 */
public final class ExternalVariableResolver implements VariableResolver {

    private final ExternalVariableProvider provider;

    public ExternalVariableResolver(ExternalVariableProvider provider) {
        this.provider = Objects.requireNonNull(provider, "外部变量提供者不能为空");
    }

    @Override
    public VariableSource source() {
        return VariableSource.EXTERNAL;
    }

    @Override
    public ResolvedVariable resolve(VariableDefinition definition, VariableResolutionContext context,
                                    Map<String, ResolvedVariable> resolved) {
        try {
            return ResolvedVariable.from(definition, provider.fetch(definition, context));
        } catch (VariableResolutionException exception) {
            return ResolvedVariable.missing(definition, exception.getMissingReason(), null, null);
        } catch (RuntimeException exception) {
            return ResolvedVariable.missing(definition, MissingReason.FETCH_ERROR, null, null);
        }
    }
}
