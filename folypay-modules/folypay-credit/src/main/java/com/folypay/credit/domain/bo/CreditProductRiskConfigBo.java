package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import com.folypay.credit.domain.CreditProductRiskConfig;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 产品风险配置版本业务对象。 */
@Data
@AutoMapper(target = CreditProductRiskConfig.class, reverseConvertGenerate = false)
public class CreditProductRiskConfigBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long riskConfigId;
    private Long productId;
    private BigDecimal baseRate;
    private BigDecimal minInterestRate;
    private BigDecimal maxInterestRate;
    private BigDecimal riskPremiumCap;
    private String riskGradeRatesJson;
    private String catCalcVersion;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private BigDecimal trialMinAmount;
    private String termOptionsJson;
    private BigDecimal minDownPaymentRate;
    private BigDecimal maxDtiRate;
    private String autoEffectiveFlag;
    private String changeSummary;
    private LocalDateTime effectiveTime;
    private LocalDateTime expireTime;
    private String remark;
    private String operatorId;
    private String approvalOpinion;
}
