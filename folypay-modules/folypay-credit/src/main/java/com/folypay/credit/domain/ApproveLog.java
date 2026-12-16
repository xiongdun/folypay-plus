package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;


/**
 * 审批记录 approve_log
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("approve_log")
public class ApproveLog extends BaseEntity {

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
     * 审批节点
     */
    private String node;

    /**
     * 审批人
     */
    private String approver;

    /**
     * 审批动作
     */
    private String action;

    /**
     * 关联风险决策ID
     */
    private Long riskDecisionId;

    /**
     * 审批意见
     */
    private String opinion;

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
