package com.folypay.risk.core.datasource;

import com.folypay.risk.core.variable.VariableDefinition;
import com.folypay.risk.config.properties.RiskExternalDataProperties;

import java.util.Set;

/**
 * 外部数据查询适配器 SPI：定义数据源编码、默认授权范围、响应契约与字段映射。
 */
public interface ExternalDataQueryAdapter {

    /** 数据源规范编码。 */
    String dataSourceCode();

    /** 兼容的数据源别名。 */
    default Set<String> aliases() {
        return Set.of();
    }

    /** 供应商标识，用于调用日志与熔断键。 */
    String providerCode();

    /** 默认要求的授权范围。 */
    Set<String> defaultRequiredScopes();

    /** 校验响应结构并映射为指定变量的值。 */
    Object validateAndMap(VariableDefinition definition, Object responseValue);

    /** 创建供应商原始客户端（生产默认 HTTP JSON）。 */
    DataSourceClient rawClient(RiskExternalDataProperties.Provider config);
}
