package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 追加式贷后策略生命周期记录，不覆盖历史版本事实。 */
@Data
@TableName("risk_postloan_strategy_lifecycle")
public class RiskPostloanStrategyLifecycle {
    @TableId("lifecycle_id")
    private Long lifecycleId;
    private Long strategyId;
    private Long versionId;
    private Long relatedVersionId;
    private String action;
    private String actor;
    private String reason;
    private String beforeStatus;
    private String afterStatus;
    private String requestId;
    private String detailJson;
    private LocalDateTime occurredTime;
}
