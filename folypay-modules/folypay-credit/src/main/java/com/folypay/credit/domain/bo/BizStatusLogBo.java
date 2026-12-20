package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.BizStatusLog;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 单据状态变更记录业务对象 biz_status_log
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@AutoMapper(target = BizStatusLog.class, reverseConvertGenerate = false)
public class BizStatusLogBo implements Serializable {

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

    /** 变更前过程状态 */
    private String fromProcessStatus;

    /** 变更后过程状态 */
    private String toProcessStatus;

    /** 变更前业务状态 */
    private String fromBizStatus;

    /** 变更后业务状态 */
    private String toBizStatus;

    /** 业务动作 */
    private String action;

    /** 关联风险决策号 */
    private Long riskDecisionId;

    /** 关联事件或回写编号 */
    private String eventId;

    /** 业务事实发生时间 */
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
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
