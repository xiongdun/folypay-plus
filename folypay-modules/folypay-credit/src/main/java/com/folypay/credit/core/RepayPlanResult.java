package com.folypay.credit.core;

import lombok.Data;
import com.folypay.credit.domain.RepaySchedule;

import java.math.BigDecimal;
import java.util.List;

/**
 * 还款计划生成结果(含计划列表与汇总金额)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class RepayPlanResult {

    /**
     * 还款计划列表(按期)
     */
    private List<RepaySchedule> schedules;

    /**
     * 总利息
     */
    private BigDecimal totalInterest;

    /**
     * 总税费(IVA)
     */
    private BigDecimal totalTax;

    /**
     * 总费用
     */
    private BigDecimal totalFee;

    /**
     * 本息费税合计
     */
    private BigDecimal totalAmount;

    /** 按实际还款计划折算的 CAT 总年化成本 */
    private BigDecimal catRate;

    /** 利息、税费与服务费合计成本 */
    private BigDecimal totalCost;

}
