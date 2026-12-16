package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险人工复审追加动作 risk_review_action。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_review_action")
public class RiskReviewAction extends BaseEntity {

    /** 复审动作ID */
    @TableId(value = "action_id")
    private Long actionId;
    /** 复审任务ID */
    private Long reviewTaskId;
    /** 原决策ID */
    private Long decisionId;
    /** 任务内动作序号 */
    private Integer actionSeq;
    /** 复审轮次 */
    private Integer reviewRound;
    /** 动作类型 */
    private String actionType;
    /** 操作人ID */
    private Long operatorId;
    /** 操作人姓名 */
    private String operatorName;
    /** 操作岗位 */
    private String operatorRole;
    /** 动作前任务状态 */
    private String beforeStatus;
    /** 动作后任务状态 */
    private String afterStatus;
    /** 机器原风险结论 */
    private String beforeResult;
    /** 人工最终风险结论 */
    private String afterResult;
    /** 理由码 */
    private String reasonCode;
    /** 复审意见 */
    private String opinion;
    /** 补件项目或材料清单 */
    private String supplementItems;
    /** 加密补件材料URI */
    private String supplementUri;
    /** 补件截止时间 */
    private LocalDateTime supplementDeadline;
    /** 岗位分离校验状态 */
    private String separationCheckStatus;
    /** 硬限制校验状态 */
    private String hardLimitCheckStatus;
    /** 动作状态 */
    private String actionStatus;
    /** 动作时间 */
    private LocalDateTime actionTime;
    /** 失败原因 */
    private String errorMsg;
    /** 备注 */
    private String remark;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
