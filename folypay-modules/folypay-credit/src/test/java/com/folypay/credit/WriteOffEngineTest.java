package com.folypay.credit;

import com.folypay.credit.core.WriteOffEngine;
import com.folypay.credit.core.WriteOffResult;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.enums.RepayScheduleStatusEnum;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 还款核销引擎单元测试(顺序冲抵/部分还款/结清)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
class WriteOffEngineTest {

    private final WriteOffEngine engine = new WriteOffEngine();

    private RepaySchedule buildSchedule(String fee, String overdue, String interest, String tax, String principal) {
        RepaySchedule s = new RepaySchedule();
        s.setPeriod(1);
        s.setFee(new BigDecimal(fee));
        s.setOverdueFee(new BigDecimal(overdue));
        s.setInterest(new BigDecimal(interest));
        s.setTax(new BigDecimal(tax));
        s.setPrincipal(new BigDecimal(principal));
        s.setPaidFee(BigDecimal.ZERO);
        s.setPaidInterest(BigDecimal.ZERO);
        s.setPaidTax(BigDecimal.ZERO);
        s.setPaidPrincipal(BigDecimal.ZERO);
        s.setRemainAmount(new BigDecimal(fee).add(new BigDecimal(overdue)).add(new BigDecimal(interest))
            .add(new BigDecimal(tax)).add(new BigDecimal(principal)));
        return s;
    }

    @Test
    void testWriteOffOrder() {
        // 费用10 罚息5 利息100 税16 本金1000, 核销50: 费用10->罚息5->利息35
        RepaySchedule s = buildSchedule("10", "5", "100", "16", "1000");
        WriteOffResult result = engine.writeOff(List.of(s), new BigDecimal("50"));
        assertEquals(0, result.getFee().compareTo(new BigDecimal("10")));
        assertEquals(0, result.getOverdue().compareTo(new BigDecimal("5")));
        assertEquals(0, result.getInterest().compareTo(new BigDecimal("35")));
        assertEquals(0, result.getTax().compareTo(BigDecimal.ZERO));
        assertEquals(0, result.getPrincipal().compareTo(BigDecimal.ZERO));
    }

    @Test
    void testWriteOffFullSchedule() {
        RepaySchedule s = buildSchedule("10", "5", "100", "16", "1000");
        engine.writeOff(List.of(s), new BigDecimal("1131"));
        assertEquals(RepayScheduleStatusEnum.PAID.getCode(), s.getBizStatus());
        assertEquals(0, s.getRemainAmount().compareTo(BigDecimal.ZERO));
    }

    @Test
    void testWriteOffPartial() {
        RepaySchedule s = buildSchedule("0", "0", "100", "0", "1000");
        engine.writeOff(List.of(s), new BigDecimal("50"));
        assertEquals(RepayScheduleStatusEnum.PARTIAL.getCode(), s.getBizStatus());
    }

    @Test
    void testOverdueWriteOffKeepsPeriodRemainingPenaltyAndOverdueStatus() {
        RepaySchedule s = buildSchedule("0", "100", "0", "0", "1000");
        s.setPeriod(2);
        s.setBizStatus(RepayScheduleStatusEnum.OVERDUE.getCode());

        WriteOffResult result = engine.writeOff(List.of(s), new BigDecimal("50"));

        assertEquals(2, s.getPeriod());
        assertEquals(0, result.getOverdue().compareTo(new BigDecimal("50")));
        assertEquals(0, s.getOverdueFee().compareTo(new BigDecimal("50")));
        assertEquals(0, s.getRemainAmount().compareTo(new BigDecimal("1050")));
        assertEquals(RepayScheduleStatusEnum.OVERDUE.getCode(), s.getBizStatus());

        engine.writeOff(List.of(s), new BigDecimal("1050"));
        assertEquals(0, s.getRemainAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, s.getOverdueFee().compareTo(BigDecimal.ZERO));
        assertEquals(RepayScheduleStatusEnum.PAID.getCode(), s.getBizStatus());
    }

}
