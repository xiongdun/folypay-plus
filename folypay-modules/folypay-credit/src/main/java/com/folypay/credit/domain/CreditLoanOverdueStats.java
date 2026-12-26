package com.folypay.credit.domain;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户历史逾期与最近还款行为聚合，用于用信风险快照。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
public class CreditLoanOverdueStats {

    private Long overdueScheduleCount;
    private BigDecimal overdueAmount;
    private LocalDateTime earliestOverdueDueDate;
    private Long overdueLoanCount;
    private LocalDateTime lastRepaymentTime;
}
