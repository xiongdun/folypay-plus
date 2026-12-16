package com.folypay.risk.core.variable;

import com.folypay.risk.enums.MissingReason;

import java.time.Instant;

/**
 * 来源数据的最小快照；空值必须带明确缺失原因，真实零值保持原值。
 *
 * @param value 原始值
 * @param eventTime 业务发生时间
 * @param availableTime 数据可用时间
 * @param missingReason 缺失原因
 */
public record VariableSnapshot(
    Object value,
    Instant eventTime,
    Instant availableTime,
    MissingReason missingReason
) {
    public VariableSnapshot {
        missingReason = missingReason == null ? MissingReason.NONE : missingReason;
        if (value == null && missingReason == MissingReason.NONE) {
            throw new IllegalArgumentException("空值必须声明缺失原因");
        }
        if (value != null && missingReason != MissingReason.NONE) {
            throw new IllegalArgumentException("有值变量不得同时声明缺失原因");
        }
    }

    public static VariableSnapshot present(Object value, Instant eventTime, Instant availableTime) {
        if (value == null) {
            throw new IllegalArgumentException("有值快照不能接收 null");
        }
        return new VariableSnapshot(value, eventTime, availableTime, MissingReason.NONE);
    }

    public static VariableSnapshot missing(MissingReason reason) {
        if (reason == null || reason == MissingReason.NONE) {
            throw new IllegalArgumentException("缺失快照必须声明具体原因");
        }
        return new VariableSnapshot(null, null, null, reason);
    }
}
