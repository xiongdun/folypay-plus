package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskModelValidation;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/** 风险模型独立验证业务对象。 */
@Data
@AutoMapper(target = RiskModelValidation.class, reverseConvertGenerate = false)
public class RiskModelValidationBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 验证记录ID */
    @NotNull(message = "验证记录ID不能为空", groups = EditGroup.class)
    private Long validationId;
    /** 验证记录编号 */
    @NotBlank(message = "验证记录编号不能为空", groups = AddGroup.class)
    private String validationNo;
    /** 模型版本ID */
    @NotNull(message = "模型版本ID不能为空", groups = AddGroup.class)
    private Long modelVersionId;
    /** 验证类型 */
    @NotBlank(message = "验证类型不能为空", groups = AddGroup.class)
    private String validationType;
    /** 验证人员ID */
    @NotNull(message = "验证人员不能为空", groups = AddGroup.class)
    private Long validatorId;
    /** 开发负责人ID，由服务端按模型版本固定 */
    private Long developerId;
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
    /** 稳定性PSI */
    private BigDecimal stabilityMetric;
    /** 校准误差 */
    private BigDecimal calibrationMetric;
    /** AUC/KS/PSI/校准/解释/公平性指标和门禁(JSON) */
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
    /** 验证报告URI */
    private String reportUri;
    /** 验证报告SHA-256 */
    private String reportHash;
    /** 验证结论 */
    private String conclusion;
    /** 验证完成时间 */
    private LocalDateTime validatedTime;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
