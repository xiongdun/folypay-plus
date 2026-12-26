package com.folypay.risk.core.variable;

import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;

import java.util.Map;
import java.util.Objects;

/**
 * 按变量版本、主体及固定离线数据版本读取变量。
 */
public final class OfflineVariableResolver implements VariableResolver {

    private final OfflineVariableRepository repository;

    public OfflineVariableResolver(OfflineVariableRepository repository) {
        this.repository = Objects.requireNonNull(repository, "离线变量仓库不能为空");
    }

    @Override
    public VariableSource source() {
        return VariableSource.OFFLINE;
    }

    @Override
    public ResolvedVariable resolve(VariableDefinition definition, VariableResolutionContext context,
                                    Map<String, ResolvedVariable> resolved) {
        try {
            VariableSnapshot snapshot = repository.findAsOf(definition.variableCode(), definition.calculationVersion(),
                context.subjectKey(), context.dataVersion(), context.decisionTime());
            return ResolvedVariable.from(definition, snapshot);
        } catch (VariableResolutionException exception) {
            return ResolvedVariable.missing(definition, exception.getMissingReason(), null, null);
        } catch (RuntimeException exception) {
            return ResolvedVariable.missing(definition, MissingReason.SOURCE_UNAVAILABLE, null, null);
        }
    }
}
