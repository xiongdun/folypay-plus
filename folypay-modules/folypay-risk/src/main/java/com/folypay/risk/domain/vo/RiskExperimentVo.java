package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskExperiment;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险策略冠军挑战者实验视图对象。
 */
@Data
@AutoMapper(target = RiskExperiment.class)
public class RiskExperimentVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 实验ID */
    private Long experimentId;
    /** 实验编码 */
    private String experimentCode;
    /** 实验名称 */
    private String experimentName;
    /** 实验对象类型 */
    private String subjectType;
    /** 实验场景 */
    private String sceneCode;
    /** 冠军策略ID */
    private Long championId;
    /** 冠军版本ID */
    private Long championVersionId;
    /** 挑战者策略ID */
    private Long challengerId;
    /** 挑战者版本ID */
    private Long challengerVersionId;
    /** 实验产品ID */
    private Long productId;
    /** 实验渠道 */
    private String channel;
    /** 实验客群 */
    private String customerGroup;
    /** 挑战者流量比例 */
    private BigDecimal trafficRate;
    /** 实验开始时间 */
    private LocalDateTime startTime;
    /** 实验结束时间 */
    private LocalDateTime endTime;
    /** 观察期(天) */
    private Integer observationDays;
    /** 评价口径及晋级条件(JSON) */
    private String metricDefinitionJson;
    /** 实验护栏(JSON) */
    private String guardrailJson;
    /** 实验样本数 */
    private Long sampleCount;
    /** 成熟样本数 */
    private Long matureSampleCount;
    /** 实验结果摘要(JSON) */
    private String resultSummary;
    /** 实验状态 */
    private String experimentStatus;
    /** 晋级审批人 */
    private String promotionApprover;
    /** 晋级审批时间 */
    private LocalDateTime promotionTime;
    /** 晋级审批意见 */
    private String promotionOpinion;
    /** 备注 */
    private String remark;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新时间 */
    private LocalDateTime updateTime;
}
