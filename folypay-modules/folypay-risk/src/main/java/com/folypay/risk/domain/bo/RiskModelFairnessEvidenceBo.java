package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/** 模型群体公平性验证证据保存请求。 */
@Data
public class RiskModelFairnessEvidenceBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @NotNull(message = "模型版本ID不能为空")
    private Long modelVersionId;
    @NotNull(message = "验证人不能为空")
    private Long validatorId;
    private String validationNo;
    @NotBlank(message = "受保护群体属性不能为空")
    private String protectedAttribute;
    @NotBlank(message = "群体指标JSON不能为空")
    private String groupsJson;
    @NotNull(message = "公平性差异不能为空")
    @DecimalMin(value = "0", message = "公平性差异不能小于0")
    private BigDecimal fairnessGap;
    @NotNull(message = "公平性差异上限不能为空")
    @DecimalMin(value = "0", message = "公平性差异上限不能小于0")
    private BigDecimal maxFairnessGap;
    @NotBlank(message = "公平性验证报告不能为空")
    private String reportUri;
    @NotBlank(message = "公平性验证报告哈希不能为空")
    private String reportHash;
    private String conclusion;
}
