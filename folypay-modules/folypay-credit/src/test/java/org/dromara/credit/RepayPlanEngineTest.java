package org.dromara.credit;

import org.dromara.credit.core.RepayPlanEngine;
import org.dromara.credit.core.RepayPlanResult;
import org.dromara.credit.domain.LoanContract;
import org.dromara.credit.domain.RepaySchedule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 计息与还款计划引擎单元测试(四种还款方式算法验证)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
class RepayPlanEngineTest {

    private final RepayPlanEngine engine = new RepayPlanEngine();

    private LoanContract buildContract(String method, String principal, String rate, int term) {
        LoanContract c = new LoanContract();
        c.setLoanContractId(1L);
        c.setCreditContractId(2L);
        c.setPrincipal(new BigDecimal(principal));
        c.setInterestRate(new BigDecimal(rate));
        c.setLoanTerm(term);
        c.setRepayMethod(method);
        c.setDisburseTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        return c;
    }

    private BigDecimal principalSum(RepayPlanResult r) {
        return r.getSchedules().stream().map(RepaySchedule::getPrincipal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    void testEqualInstallment() {
        LoanContract c = buildContract("EQUAL_INSTALLMENT", "12000", "0.12", 12);
        RepayPlanResult r = engine.generate(c, new BigDecimal("0.16"), BigDecimal.ZERO);
        assertEquals(12, r.getSchedules().size());
        assertEquals(0, principalSum(r).compareTo(new BigDecimal("12000")));
        assertTrue(r.getTotalInterest().compareTo(BigDecimal.ZERO) > 0);
        // 等额本息: 前11期(本金+利息)月供一致(末期做尾差调整)
        BigDecimal firstPayment = r.getSchedules().get(0).getPrincipal().add(r.getSchedules().get(0).getInterest());
        BigDecimal secondPayment = r.getSchedules().get(1).getPrincipal().add(r.getSchedules().get(1).getInterest());
        assertEquals(0, firstPayment.compareTo(secondPayment));
    }

    @Test
    void testEqualPrincipal() {
        LoanContract c = buildContract("EQUAL_PRINCIPAL", "12000", "0.12", 12);
        RepayPlanResult r = engine.generate(c, BigDecimal.ZERO, BigDecimal.ZERO);
        assertEquals(12, r.getSchedules().size());
        assertEquals(0, r.getSchedules().get(0).getPrincipal().compareTo(new BigDecimal("1000.00")));
        assertEquals(0, principalSum(r).compareTo(new BigDecimal("12000")));
        // 等额本金: 利息逐期递减
        BigDecimal first = r.getSchedules().get(0).getInterest();
        BigDecimal last = r.getSchedules().get(11).getInterest();
        assertTrue(first.compareTo(last) > 0);
    }

    @Test
    void testInterestFirst() {
        LoanContract c = buildContract("INTEREST_FIRST", "12000", "0.12", 12);
        RepayPlanResult r = engine.generate(c, BigDecimal.ZERO, BigDecimal.ZERO);
        assertEquals(0, r.getSchedules().get(0).getPrincipal().compareTo(BigDecimal.ZERO));
        assertEquals(0, r.getSchedules().get(11).getPrincipal().compareTo(new BigDecimal("12000")));
        // 先息后本: 每期利息=12000*0.01=120
        assertEquals(0, r.getSchedules().get(0).getInterest().compareTo(new BigDecimal("120.00")));
    }

    @Test
    void testDaily() {
        LoanContract c = buildContract("DAILY", "12000", "0.36", 30);
        RepayPlanResult r = engine.generate(c, BigDecimal.ZERO, BigDecimal.ZERO);
        assertEquals(1, r.getSchedules().size());
        // 随借随还: 利息=12000*0.001*30=360
        assertEquals(0, r.getSchedules().get(0).getInterest().compareTo(new BigDecimal("360.00")));
        assertEquals(0, principalSum(r).compareTo(new BigDecimal("12000")));
    }

}
