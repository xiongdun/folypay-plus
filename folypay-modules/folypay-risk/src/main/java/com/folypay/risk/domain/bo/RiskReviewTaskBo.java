package com.folypay.risk.domain.bo;

import com.folypay.risk.domain.RiskReviewTask;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 人工复审队列查询对象。
 */
@Data
@AutoMapper(target = RiskReviewTask.class, reverseConvertGenerate = false)
public class RiskReviewTaskBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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
    /** 任务状态 */
    private String taskStatus;
    /** 队列优先级 */
    private String priority;
    /** 所需人员技能编码 */
    private String skillCode;
    /** 当前处理人ID */
    private Long assigneeId;
    /** 截止时间范围等扩展查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
