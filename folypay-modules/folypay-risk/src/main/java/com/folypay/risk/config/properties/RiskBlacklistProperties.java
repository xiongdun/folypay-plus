package com.folypay.risk.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 证据化名单体系配置；导入、评分、自动过期与挑战加验默认关闭。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
@Component
@ConfigurationProperties(prefix = "risk.blacklist")
public class RiskBlacklistProperties {

    /** 名单证据体系总开关，默认关闭。 */
    private boolean enabled;

    /** 原始命中事实写入开关。 */
    private boolean evidenceEnabled;

    /** 名单导入任务开关。 */
    private boolean importEnabled;

    /** 版本化名单评分开关。 */
    private boolean scoringEnabled;

    /** 观察名单自动过期开关。 */
    private boolean autoExpireEnabled;

    /** 挑战名单触发加验开关。 */
    private boolean challengeStepUpEnabled;

    /** 当前生效的名单评分版本，启用评分时必填。 */
    private String scoringVersion;

    /** 永久名单新增或纠正是否要求审批。 */
    private boolean permanentApprovalRequired = true;

    /** 单批导入最大记录数。 */
    private int importBatchSize = 500;

    /** 是否启用本地模拟名单来源；生产环境禁止启用。 */
    private boolean mockEnabled;
}
