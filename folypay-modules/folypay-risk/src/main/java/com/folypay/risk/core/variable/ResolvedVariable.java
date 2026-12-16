package com.folypay.risk.core.variable;

import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;

import java.time.Instant;

/**
 * 完整变量快照，所有来源共用同一输出契约。
 */
public record ResolvedVariable(
    String variableCode,
    Object value,
    String dataType,
    VariableSource source,
    String sourceCode,
    Instant eventTime,
    Instant availableTime,
    String calculationVersion,
    MissingReason missingReason
) {
    public ResolvedVariable {
        if (variableCode == null || dataType == null || source == null || sourceCode == null
            || calculationVersion == null || missingReason == null) {
            throw new IllegalArgumentException("变量快照元数据不能为空");
        }
        if (value == null && missingReason == MissingReason.NONE) {
            throw new IllegalArgumentException("正常变量值不能为空");
        }
        if (value != null && missingReason != MissingReason.NONE) {
            throw new IllegalArgumentException("缺失变量不得同时有值");
        }
    }

    public boolean missing() {
        return value == null;
    }

    static ResolvedVariable from(VariableDefinition definition, VariableSnapshot snapshot) {
        if (snapshot == null) {
            return missing(definition, MissingReason.NOT_COLLECTED, null, null);
        }
        if (snapshot.value() == null) {
            return missing(definition, snapshot.missingReason(), snapshot.eventTime(), snapshot.availableTime());
        }
        return new ResolvedVariable(definition.variableCode(),
            VariableValueConverter.convert(snapshot.value(), definition.dataType(), definition.variableCode()),
            definition.dataType(), definition.source(), definition.sourceCode(), snapshot.eventTime(),
            snapshot.availableTime(), definition.calculationVersion(), MissingReason.NONE);
    }

    static ResolvedVariable missing(VariableDefinition definition, MissingReason reason,
                                    Instant eventTime, Instant availableTime) {
        MissingReason actual = reason == null || reason == MissingReason.NONE ? MissingReason.FETCH_ERROR : reason;
        return new ResolvedVariable(definition.variableCode(), null, definition.dataType(), definition.source(),
            definition.sourceCode(), eventTime, availableTime, definition.calculationVersion(), actual);
    }
}
