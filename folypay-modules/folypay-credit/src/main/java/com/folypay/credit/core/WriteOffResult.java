package com.folypay.credit.core;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 核销结果(本次核销的各项已还金额汇总)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class WriteOffResult {

    /**
     * 核销费用
     */
    private BigDecimal fee = BigDecimal.ZERO;

    /**
     * 核销罚息
     */
    private BigDecimal overdue = BigDecimal.ZERO;

    /**
     * 核销利息
     */
    private BigDecimal interest = BigDecimal.ZERO;

    /**
     * 核销税费
     */
    private BigDecimal tax = BigDecimal.ZERO;

    /**
     * 核销本金
     */
    private BigDecimal principal = BigDecimal.ZERO;

    /**
     * 本次核销合计
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public BigDecimal total() {
        return fee.add(overdue).add(interest).add(tax).add(principal);
    }

}
