package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 单期还款计划或方案预览，金额只来自持久化事实或既有计息引擎。 */
@Data
public class RemoteRepayScheduleVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Integer period;
    private LocalDateTime dueDate;
    private BigDecimal principal;
    private BigDecimal interest;
    private BigDecimal fee;
    private BigDecimal tax;
    private BigDecimal overdueFee;
    private BigDecimal paidPrincipal;
    private BigDecimal paidInterest;
    private BigDecimal paidFee;
    private BigDecimal paidTax;
    private BigDecimal remainAmount;
    private String bizStatus;
    private LocalDateTime settleDate;
}
