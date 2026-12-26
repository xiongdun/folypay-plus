package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 影子策略逐请求差异记录 risk_strategy_shadow_diff。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_strategy_shadow_diff")
public class RiskStrategyShadowDiff extends BaseEntity {

    @TableId(value = "diff_id")
    private Long diffId;
    private Long releaseId;
    private Long strategyId;
    private Long strategyVersionId;
    private String strategyVersion;
    private Long championReleaseId;
    private Long decisionId;
    private String requestId;
    private Long productId;
    private String channel;
    private LocalDateTime decisionTime;
    private String differentFlag;
    private String failedFlag;
    private String failureReason;
    private String impactScope;
    private String championNodesJson;
    private String shadowNodesJson;
    private String resultSummaryJson;
    @TableLogic
    private String delFlag;
}
