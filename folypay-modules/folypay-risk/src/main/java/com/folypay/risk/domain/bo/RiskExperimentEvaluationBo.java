package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Map;

/**
 * 实验成熟样本观察结果。
 */
@Data
public class RiskExperimentEvaluationBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 实验样本数 */
    @NotNull(message = "实验样本数不能为空")
    @Min(value = 0, message = "实验样本数不能小于0")
    private Long sampleCount;
    /** 成熟样本数 */
    @NotNull(message = "成熟样本数不能为空")
    @Min(value = 0, message = "成熟样本数不能小于0")
    private Long matureSampleCount;
    /** 评价指标值 */
    @NotNull(message = "评价指标不能为空")
    private Map<String, BigDecimal> metrics;
}
