package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.time.LocalDateTime;

/**
 * 单据状态变更记录 biz_status_log
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_status_log")
public class BizStatusLog extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "log_id")
    private Long logId;

    /**
     * 业务类型
     */
    private String bizType;

    /**
     * 业务单据ID
     */
    private Long bizId;

    /**
     * 业务单据号
     */
    private String bizNo;

    /**
     * 状态字段
     */
    private String field;

    /**
     * 变更前状态
     */
    private String fromStatus;

    /**
     * 变更后状态
     */
    private String toStatus;

    /**
     * 变更前过程状态
     */
    private String fromProcessStatus;

    /**
     * 变更后过程状态
     */
    private String toProcessStatus;

    /**
     * 变更前业务状态
     */
    private String fromBizStatus;

    /**
     * 变更后业务状态
     */
    private String toBizStatus;

    /**
     * 业务动作
     */
    private String action;

    /**
     * 关联风险决策号
     */
    private Long riskDecisionId;

    /**
     * 关联事件或回写编号
     */
    private String eventId;

    /**
     * 业务事实发生时间
     */
    private LocalDateTime occurredTime;

    /**
     * 变更原因
     */
    private String changeReason;

    /**
     * 操作人
     */
    private String operator;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}
