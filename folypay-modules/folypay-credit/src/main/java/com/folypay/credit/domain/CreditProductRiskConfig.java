package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 信贷产品风险配置版本 credit_product_risk_config。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_product_risk_config")
public class CreditProductRiskConfig extends BaseEntity {

    @TableId(value = "risk_config_id")
    private Long riskConfigId;
    private Long productId;
    private Integer versionNo;
    /** DRAFT/PENDING_APPROVAL/APPROVED/ACTIVE/REJECTED/ROLLED_BACK */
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
    @TableLogic
    private String delFlag;
}
