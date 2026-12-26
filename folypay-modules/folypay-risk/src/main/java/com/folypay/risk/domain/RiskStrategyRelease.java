package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险策略发布记录 risk_strategy_release。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_strategy_release")
public class RiskStrategyRelease extends BaseEntity {

    /** 发布ID */
    @TableId(value = "release_id")
    private Long releaseId;
    /** 唯一发布单号 */
    private String releaseNo;
    /** 策略ID */
    private Long strategyId;
    /** 目标策略版本ID */
    private Long strategyVersionId;
    /** 发布场景 */
    private String sceneCode;
    /** 发布类型(NEW/ROLLBACK) */
    private String releaseType;
    /** 运行模式(ONLINE/SHADOW/GRAY) */
    private String releaseMode;
    /** 上一发布ID */
    private Long previousReleaseId;
    /** 回滚目标有效版本ID */
    private Long rollbackTargetVersionId;
    /** 灰度产品ID，空为全部 */
    private Long productId;
    /** 灰度渠道，空为全部 */
    private String channel;
    /** 灰度客群，空为全部 */
    private String customerGroup;
    /** 流量比例(0至100) */
    private BigDecimal trafficRate;
    /** 路由规则(JSON) */
    private String routeRuleJson;
    /** 观察期及护栏(JSON) */
    private String guardrailJson;
    /** 审批状态 */
    private String approvalStatus;
    /** 提交人 */
    private String submitter;
    /** 所需审批人数(1单审 2双人复核) */
    private Integer requiredApprovals;
    /** 第二审批人 */
    private String secondApprover;
    /** 第二审批时间 */
    private LocalDateTime secondApprovalTime;
    /** 第二审批意见 */
    private String secondApprovalOpinion;
    /** 审批历史与违规尝试记录(JSON) */
    private String approvalHistoryJson;
    /** 审批人 */
    private String approver;
    /** 审批时间 */
    private LocalDateTime approvalTime;
    /** 审批意见 */
    private String approvalOpinion;
    /** 发布状态 */
    private String releaseStatus;
    /** 计划生效时间 */
    private LocalDateTime effectiveTime;
    /** 计划失效时间 */
    private LocalDateTime expireTime;
    /** 实际开始时间 */
    private LocalDateTime actualStartTime;
    /** 实际结束时间 */
    private LocalDateTime actualEndTime;
    /** 影子运行结果和差异摘要(JSON) */
    private String shadowDiffSummary;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
