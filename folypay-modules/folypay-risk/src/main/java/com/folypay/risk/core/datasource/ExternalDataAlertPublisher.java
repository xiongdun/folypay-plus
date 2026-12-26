package com.folypay.risk.core.datasource;

/**
 * 外部数据适配异常告警输出端口。
 */
@FunctionalInterface
public interface ExternalDataAlertPublisher {

    void publish(ExternalDataAlert alert);
}
