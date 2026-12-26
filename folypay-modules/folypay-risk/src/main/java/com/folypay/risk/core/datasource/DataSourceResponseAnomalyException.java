package com.folypay.risk.core.datasource;

/**
 * 外部数据源响应结构、字段缺失或类型不符合已批准契约时抛出，禁止写入特征。
 */
public class DataSourceResponseAnomalyException extends RuntimeException {

    private final String code;
    private final String field;

    public DataSourceResponseAnomalyException(String code, String field, String message) {
        super(message);
        this.code = code;
        this.field = field;
    }

    public String getCode() {
        return code;
    }

    public String getField() {
        return field;
    }
}
