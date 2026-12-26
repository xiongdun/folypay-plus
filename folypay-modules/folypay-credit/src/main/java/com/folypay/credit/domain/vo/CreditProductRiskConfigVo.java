package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import com.folypay.credit.domain.CreditProductRiskConfig;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 产品风险配置版本视图对象。 */
@Data
@AutoMapper(target = CreditProductRiskConfig.class)
public class CreditProductRiskConfigVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long riskConfigId;
    private Long productId;
    private Integer versionNo;
    private String configStatus;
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
    private String submittedBy;
    private LocalDateTime submittedTime;
    private String approvedBy;
    private LocalDateTime approvedTime;
    private LocalDateTime effectiveTime;
    private LocalDateTime expireTime;
    private String configHash;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
