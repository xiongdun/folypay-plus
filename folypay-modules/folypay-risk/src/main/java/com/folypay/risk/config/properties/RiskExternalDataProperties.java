package com.folypay.risk.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 外部数据源接入配置；默认关闭，凭证仅允许通过环境变量注入。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
@Component
@ConfigurationProperties(prefix = "risk.external-data")
public class RiskExternalDataProperties {

    /** 外部数据源总开关，默认关闭。 */
    private boolean enabled;

    /** 外部依赖超时或异常时的降级路径：FAIL/MANUAL/WAITING_DATA。 */
    private String degradePath = "WAITING_DATA";

    /** 单次决策允许的最大外部调用次数。 */
    private int maxCallsPerDecision = 10;

    /** 同一主体在缓存有效期内的结果复用与同决策去重。 */
    private boolean subjectCacheEnabled = true;

    /**
     * 按数据源编码配置的接入参数。凭证字段只允许由环境变量注入，不提供默认值。
     */
    private Map<String, Provider> providers = new LinkedHashMap<>();

    /** 单个外部数据源的接入与预算配置。 */
    @Data
    public static class Provider {

        /** 是否启用该数据源。 */
        private boolean enabled;

        /** 调用授权目的，必须在调用前校验。 */
        private String purpose;

        /** 服务地址。 */
        private String baseUrl;

        /** 访问凭证标识，仅允许环境变量注入。 */
        private String apiKey;

        /** 访问密钥，仅允许环境变量注入。 */
        private String apiSecret;

        /** 连接超时。 */
        private Duration connectTimeout = Duration.ofSeconds(2);

        /** 请求超时。 */
        private Duration requestTimeout = Duration.ofSeconds(3);

        /** 主体结果缓存有效期。 */
        private Duration cacheTtl = Duration.ofHours(24);

        /** 单次调用费用，用于预算与成本记录。 */
        private BigDecimal feeAmount = BigDecimal.ZERO;

        /** 该数据源要求的授权范围；为空时使用适配器默认范围。 */
        private java.util.Set<String> requiredScopes = new java.util.LinkedHashSet<>();

        /** 每日调用配额，0 表示不单独限额。 */
        private long dailyQuota;

        /** 每日成本预算，0 表示不单独限额。 */
        private BigDecimal dailyBudget = BigDecimal.ZERO;

        /** 预算告警与限流阈值比例。 */
        private BigDecimal alertThreshold = new BigDecimal("0.8");

        /** 是否为本地模拟数据源；生产环境禁止启用。 */
        private boolean mockEnabled;
    }
}
