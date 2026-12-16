package com.folypay.risk.core.datasource;

import com.folypay.risk.domain.RiskDatasourceLog;

/**
 * 数据源调用日志及费用记录端口。
 */
@FunctionalInterface
public interface DataSourceCallRecorder {

    void record(RiskDatasourceLog callLog);
}
