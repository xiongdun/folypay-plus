package com.folypay.risk.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 贷后配置化策略、自动派发与观察期配置；默认关闭且高影响动作默认要求审批。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
@Component
@ConfigurationProperties(prefix = "risk.postloan")
public class RiskPostloanProperties {

    /** 贷后配置化能力总开关，默认关闭。 */
    private boolean enabled;

    /** 是否启用可配置贷后策略替代固定内置策略。 */
    private boolean configurableStrategyEnabled;

    /** 处置动作是否在事务提交后自动派发。 */
    private boolean autoDispatchEnabled;

    /** 高影响处置是否必须审批，默认必须。 */
    private boolean highImpactApprovalRequired = true;

    /** 自动派发最大重试次数。 */
    private int dispatchMaxAttempts = 5;

    /** 自动派发重试退避间隔。 */
    private Duration dispatchBackoff = Duration.ofMinutes(2);

    /** 长时间待执行动作触发告警的阈值。 */
    private Duration pendingAlertAfter = Duration.ofHours(24);

    /** 处置效果观察期天数。 */
    private int observationDays = 30;

    /** 是否启用本地模拟贷后动作执行；生产环境禁止启用。 */
    private boolean mockEnabled;
}
