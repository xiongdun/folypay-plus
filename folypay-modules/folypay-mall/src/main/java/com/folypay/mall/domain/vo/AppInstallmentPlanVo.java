package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 客户可选分期方案及金额、税费和还款预览。 */
@Data
public class AppInstallmentPlanVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String planId;
    private Integer planVersion;
    private String status;
    private BigDecimal amount;
    private Integer term;
    private BigDecimal interestRate;
    private BigDecimal feeAmount;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private String currency;
    private LocalDateTime expireTime;
    private List<AppRepayScheduleVo> repaymentPreview = new ArrayList<>();
}
