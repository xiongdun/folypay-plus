package com.folypay.risk.core.datasource;

import com.folypay.risk.domain.RiskDatasourceLog;

import java.util.Objects;

/**
 * 数据源调用结果及对应日志。
 */
public record DataSourceCallResult(
    DataSourceResponseStatus status,
    boolean called,
    DataSourceResponse response,
    RiskDatasourceLog callLog
) {
    public DataSourceCallResult {
        Objects.requireNonNull(status, "数据源响应状态不能为空");
        Objects.requireNonNull(callLog, "数据源调用日志不能为空");
        if (status == DataSourceResponseStatus.SUCCESS && (!called || response == null)) {
            throw new IllegalArgumentException("成功结果必须实际调用并包含响应");
        }
    }

    public boolean successful() {
        return status == DataSourceResponseStatus.SUCCESS;
    }
}
