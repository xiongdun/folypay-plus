package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险模型独立验证记录 risk_model_validation。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_model_validation")
public class RiskModelValidation extends BaseEntity {

    /** 模型验证ID */
    @TableId(value = "validation_id")
    private Long validationId;
    /** 验证记录编号 */
    private String validationNo;
    /** 模型版本ID */
    private Long modelVersionId;
    /** 验证类型 */
    private String validationType;
    /** 验证人员ID */
    private Long validatorId;
    /** 开发负责人ID */
    private Long developerId;
    /** 独立性满足标志 */
    private String independentFlag;
    /** 验证样本范围(JSON) */
    private String sampleScope;
    /** 验证样本开始时间 */
    private LocalDateTime sampleStartTime;
    /** 验证样本结束时间 */
    private LocalDateTime sampleEndTime;
    /** 验证样本数 */
    private Long sampleCount;
    /** 跨时间样本标志 */
    private String ootFlag;
    /** 区分度指标 */
    private BigDecimal discriminationMetric;
    /** 稳定性PSI指标 */
    private BigDecimal stabilityMetric;
    /** 校准误差指标 */
    private BigDecimal calibrationMetric;
    /** 完整验证指标及门禁(JSON) */
    private String metricsJson;
    /** 跨时间验证状态 */
    private String ootStatus;
    /** 区分度状态 */
    private String discriminationStatus;
    /** 稳定性状态 */
    private String stabilityStatus;
    /** 校准状态 */
    private String calibrationStatus;
    /** 解释性状态 */
    private String explainabilityStatus;
    /** 公平性状态 */
    private String fairnessStatus;
    /** 综合验证状态 */
    private String validationStatus;
    /** 独立验证报告URI */
    private String reportUri;
    /** 验证报告SHA-256哈希 */
    private String reportHash;
    /** 独立验证结论 */
    private String conclusion;
    /** 验证完成时间 */
    private LocalDateTime validatedTime;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
