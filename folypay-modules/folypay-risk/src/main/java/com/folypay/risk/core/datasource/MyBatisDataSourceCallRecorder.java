package com.folypay.risk.core.datasource;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskDatasourceLog;
import com.folypay.risk.mapper.RiskDatasourceLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 将数据源调用和费用证据保存到既有 risk_datasource_log 表。
 */
@Component
@RequiredArgsConstructor
public class MyBatisDataSourceCallRecorder implements DataSourceCallRecorder {

    private final RiskDatasourceLogMapper datasourceLogMapper;

    @Override
    public void record(RiskDatasourceLog callLog) {
        if (datasourceLogMapper.insert(callLog) != 1) {
            throw new ServiceException("数据源调用日志保存失败");
        }
    }
}
