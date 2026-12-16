package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.ApproveLog;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 审批记录视图对象 approve_log
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = ApproveLog.class)
public class ApproveLogVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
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
     * 创建时间
     */
    private LocalDateTime createTime;

}
