package com.folypay.risk.domain.bo;

import com.folypay.risk.core.strategy.StrategyRegressionSample;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 使用已批准历史样本执行策略回归的命令。
 */
@Data
public class RiskStrategyRegressionBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 历史样本及其固定变量、原执行结果 */
    @NotEmpty(message = "历史回归样本不能为空")
    @Valid
    private List<StrategyRegressionSample> samples;
    /** 允许差异率，取值0至1 */
    @NotNull(message = "允许差异率不能为空")
    @DecimalMin(value = "0.0", message = "允许差异率不能小于0")
    @DecimalMax(value = "1.0", message = "允许差异率不能大于1")
    private BigDecimal allowedDifferenceRate;
}
