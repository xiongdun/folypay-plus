package com.folypay.risk.core.datasource;

import java.time.Instant;

/**
 * 外部数据源返回的值及完整时点证据。
 */
public record DataSourceResponse(
    Object value,
    Instant eventTime,
    Instant availableTime,
    String responseHash,
    String responseUri,
    Integer httpStatus
) {
    public DataSourceResponse {
        if (value == null || eventTime == null || availableTime == null) {
            throw new IllegalArgumentException("数据源成功响应必须包含值、业务时点和可用时点");
        }
    }
}
