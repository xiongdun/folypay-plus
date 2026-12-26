package com.folypay.risk.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 运营监控、回放、成本与告警闭环配置。 */
@Data
@Component
@ConfigurationProperties(prefix = "risk.operations")
public class RiskOperationsProperties {
    /** 看板默认统计窗口天数 */
    private int defaultWindowDays = 7;
    /** 看板最大统计窗口天数 */
    private int maxWindowDays = 366;
    /** 人工复审积压数量阈值 */
    private long reviewBacklogCountThreshold = 50;
    /** 人工复审最长等待阈值（分钟） */
    private long reviewBacklogWaitMinutes = 120;
    /** 单次批量回放最大决策数 */
    private int replayBatchLimit = 200;
    /** 预算告警阈值 */
    private double budgetAlertThreshold = 0.8;
}
