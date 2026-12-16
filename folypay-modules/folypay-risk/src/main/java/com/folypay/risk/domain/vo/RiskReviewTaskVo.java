package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskReviewTask;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 人工复审任务及队列视图。
 */
@Data
@AutoMapper(target = RiskReviewTask.class)
public class RiskReviewTaskVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 复审任务ID */
    private Long reviewTaskId;
    /** 复审任务编号 */
    private String taskNo;
    /** 原决策ID */
    private Long decisionId;
    /** 业务类型 */
    private String bizType;
    /** 业务单据ID */
    private Long bizId;
    /** 客户ID */
    private Long customerId;
    /** 产品ID */
    private Long productId;
    /** 申请金额 */
    private BigDecimal applyAmount;
    /** 币种 */
    private String currency;
    /** 机器风险等级 */
    private String riskLevel;
    /** 机器原结论 */
    private String machineResult;
    /** 机器原因码 */
    private String machineReasonCodes;
    /** 人工最终结论 */
    private String finalResult;
    /** 复审类型 */
    private String reviewType;
    /** 任务状态 */
    private String taskStatus;
    /** 队列优先级 */
    private String priority;
    /** 所需人员技能编码 */
    private String skillCode;
    /** 当前处理人ID */
    private Long assigneeId;
    /** 当前处理人姓名 */
    private String assigneeName;
    /** 第一复审人ID */
    private Long firstReviewerId;
    /** 第二复核人ID */
    private Long secondReviewerId;
    /** 领取时间 */
    private LocalDateTime claimedTime;
    /** 处理或补件截止时间 */
    private LocalDateTime dueTime;
    /** 完成时间 */
    private LocalDateTime finishTime;
    /** 是否含不可推翻硬限制 */
    private String hardLimitFlag;
    /** 是否发生人工推翻 */
    private String overrideFlag;
    /** 最终或推翻理由码 */
    private String reasonCode;
    /** 最终复审意见 */
    private String opinion;
    /** 乐观锁版本 */
    private Integer version;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新时间 */
    private LocalDateTime updateTime;
}
