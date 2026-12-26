package com.folypay.risk.core.datasource;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 使用现有日志监控链路输出外部数据适配异常告警。
 */
@Slf4j
@Component
public class LoggingExternalDataAlertPublisher implements ExternalDataAlertPublisher {

    @Override
    public void publish(ExternalDataAlert alert) {
        log.warn("外部数据适配异常告警 dataSource={} provider={} variable={} code={} decisionId={} message={}",
            alert.dataSourceCode(), alert.providerCode(), alert.variableCode(), alert.anomalyCode(),
            alert.decisionId(), alert.message());
    }
}
