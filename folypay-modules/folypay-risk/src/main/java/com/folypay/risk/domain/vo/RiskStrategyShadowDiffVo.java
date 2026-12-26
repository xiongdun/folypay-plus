package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskStrategyShadowDiff;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 影子策略逐请求差异视图对象。
 */
@Data
@AutoMapper(target = RiskStrategyShadowDiff.class)
public class RiskStrategyShadowDiffVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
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
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
