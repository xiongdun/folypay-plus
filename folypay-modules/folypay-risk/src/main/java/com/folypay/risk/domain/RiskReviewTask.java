package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险人工复审任务 risk_review_task。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_review_task")
public class RiskReviewTask extends BaseEntity {

    /** 复审任务ID */
    @TableId(value = "review_task_id")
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
    /** 机器原因码(JSON数组) */
    private String machineReasonCodes;
    /** 人工最终结论 */
    private String finalResult;
    /** 复审类型 */
    private String reviewType;
    /** 任务状态 */
    private String taskStatus;
    /** 优先级 */
    private String priority;
    /** 所需技能编码 */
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
    /** 是否包含不可推翻硬限制 */
    private String hardLimitFlag;
    /** 是否发生人工推翻 */
    private String overrideFlag;
    /** 最终或推翻理由码 */
    private String reasonCode;
    /** 最终复审意见 */
    private String opinion;
    /** 乐观锁 */
    @Version
    private Integer version;
    /** 备注 */
    private String remark;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
