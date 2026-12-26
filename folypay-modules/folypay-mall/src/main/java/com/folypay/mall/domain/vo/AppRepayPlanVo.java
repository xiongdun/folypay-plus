package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 本人订单的实际借据和还款计划。 */
@Data
public class AppRepayPlanVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String mallOrderNo;
    private String billNo;
    /** NOT_DISBURSED或实际借据状态;DISBURSING不会映射为还款中。 */
    private String loanStatus;
    private String currency;
    private BigDecimal principal;
    private Integer loanTerm;
    private BigDecimal interestRate;
    private BigDecimal catRate;
    private String repayMethod;
    private LocalDateTime disburseTime;
    private BigDecimal totalInterest;
    private BigDecimal totalTax;
    private BigDecimal totalAmount;
    private List<AppRepayScheduleVo> schedules = new ArrayList<>();
    private LocalDateTime queriedAt;
}
