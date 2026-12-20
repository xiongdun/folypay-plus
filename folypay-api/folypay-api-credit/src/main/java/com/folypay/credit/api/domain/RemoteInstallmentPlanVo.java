package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 由申请与产品事实生成的可选分期方案。 */
@Data
public class RemoteInstallmentPlanVo implements Serializable {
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
    private List<RemoteRepayScheduleVo> repaymentPreview = new ArrayList<>();
}
