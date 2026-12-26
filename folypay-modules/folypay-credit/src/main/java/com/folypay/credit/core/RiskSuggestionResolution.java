package com.folypay.credit.core;

import com.folypay.credit.domain.bo.CreditProductRiskConfigBo;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险建议经产品风险配置约束后的执行方案，保留风险建议值、最终采用值、风险等级、
 * 处置码、客户文案键与 CAT/还款预览计算结果。
 */
@Data
public class RiskSuggestionResolution {
    private String error;
    private String riskGrade;
    private String dispositionCode;
    private String customerMessageKey;
    private Long riskConfigId;
    private Integer riskConfigVersion;
    private BigDecimal suggestAmount;
    private Integer suggestTerm;
    private BigDecimal suggestRate;
    private BigDecimal finalAmount;
    private Integer finalTerm;
    private BigDecimal finalRate;
    private BigDecimal finalCatRate;
    private String catCalcVersion;
    private BigDecimal monthlyPayment;
    private BigDecimal dtiRate;
    private BigDecimal downPaymentRate;
    private BigDecimal downPaymentAmount;
    private LocalDateTime earliestDisburseTime;
    private boolean autoEffective;
    private String saleTrialFlag;
    private RepayPlanResult repayPlanResult;

    public boolean passed() {
        return error == null;
    }
}
