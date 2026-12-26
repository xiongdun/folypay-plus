package com.folypay.risk.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 决策整体时延预算与数据源并行解析配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "risk.latency")
public class RiskLatencyProperties {

    /** 未单独配置场景时使用的决策整体时延预算(毫秒)，0 表示不限制。 */
    private long defaultBudgetMs = 3000;

    /** 按决策场景覆盖的时延预算(毫秒)。 */
    private Map<String, Long> sceneBudgets = new LinkedHashMap<>();

    /** 是否并行执行相互独立的在线数据源变量解析。 */
    private boolean parallelDataSourcesEnabled = true;

    /** 单次并行数据源解析使用的最大线程数。 */
    private int parallelMaxThreads = 4;

    /**
     * 解析指定场景的决策整体时延预算。
     *
     * @param sceneCode 决策场景编码
     * @return 毫秒预算，0 表示不限制
     */
    public long budgetFor(String sceneCode) {
        Long configured = sceneCode == null ? null : sceneBudgets.get(sceneCode);
        return configured == null ? defaultBudgetMs : configured;
    }
}
