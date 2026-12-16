package com.folypay.risk.core.datasource;

/**
 * 供应商适配端口，具体鉴权和报文转换由数据源适配器完成。
 */
@FunctionalInterface
public interface DataSourceClient {

    DataSourceResponse fetch(DataSourceCallRequest request) throws Exception;
}
