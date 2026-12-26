package com.folypay.risk.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 模型服务（PMML 与在线机器学习服务）接入配置；默认关闭，凭证仅允许环境变量注入。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
@Component
@ConfigurationProperties(prefix = "risk.model-service")
public class RiskModelServiceProperties {

    /** 模型服务总开关，默认关闭。 */
    private boolean enabled;

    /** 模型服务供应商标识。 */
    private String provider;

    /** 模型服务地址。 */
    private String baseUrl;

    /** 服务访问凭证，仅允许环境变量注入。 */
    private String token;

    /** 是否允许执行已发布 PMML 模型。 */
    private boolean pmmlEnabled;

    /** 连接超时。 */
    private Duration connectTimeout = Duration.ofSeconds(1);

    /** 请求超时。 */
    private Duration requestTimeout = Duration.ofSeconds(2);

    /** 模型不可用时的降级路径：FAIL/MANUAL/WAITING_DATA。 */
    private String degradePath = "MANUAL";

    /** 是否启用本地模拟模型服务；生产环境禁止启用。 */
    private boolean mockEnabled;
}
