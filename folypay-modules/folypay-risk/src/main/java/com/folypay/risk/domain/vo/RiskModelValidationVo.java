package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskModelValidation;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 风险模型独立验证视图对象。 */
@Data
@AutoMapper(target = RiskModelValidation.class)
public class RiskModelValidationVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 验证ID */ private Long validationId;
    /** 验证编号 */ private String validationNo;
    /** 模型版本ID */ private Long modelVersionId;
    /** 验证类型 */ private String validationType;
    /** 验证人 */ private Long validatorId;
    /** 开发人 */ private Long developerId;
    /** 独立性标志 */ private String independentFlag;
    /** 样本范围 */ private String sampleScope;
    /** 样本开始时间 */ private LocalDateTime sampleStartTime;
    /** 样本结束时间 */ private LocalDateTime sampleEndTime;
    /** 样本数 */ private Long sampleCount;
    /** OOT标志 */ private String ootFlag;
    /** 区分度指标 */ private BigDecimal discriminationMetric;
    /** PSI */ private BigDecimal stabilityMetric;
    /** 校准误差 */ private BigDecimal calibrationMetric;
    /** 完整指标及门禁 */ private String metricsJson;
    /** OOT状态 */ private String ootStatus;
    /** 区分度状态 */ private String discriminationStatus;
    /** 稳定性状态 */ private String stabilityStatus;
    /** 校准状态 */ private String calibrationStatus;
    /** 解释性状态 */ private String explainabilityStatus;
    /** 公平性状态 */ private String fairnessStatus;
    /** 综合状态 */ private String validationStatus;
    /** 报告URI */ private String reportUri;
    /** 报告SHA-256 */ private String reportHash;
    /** 验证结论 */ private String conclusion;
    /** 验证完成时间 */ private LocalDateTime validatedTime;
    /** 备注 */ private String remark;
    /** 创建者 */ private Long createBy;
    /** 创建时间 */ private LocalDateTime createTime;
}
