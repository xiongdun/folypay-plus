package com.folypay.credit.core;

import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.enums.RepayScheduleStatusEnum;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 还款核销引擎
 * 按 费用 -> 罚息 -> 利息 -> 税费 -> 本金 顺序冲抵, 更新计划已还与剩余, 输出核销明细
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Component
public class WriteOffEngine {

    /**
     * 按顺序核销还款计划
     *
     * @param schedules 待还计划(按期次升序)
     * @param amount    本次核销金额
     * @return 核销明细(各项已还汇总)
     * @author xiongdun
     * @since 2026/12/12
     */
    public WriteOffResult writeOff(List<RepaySchedule> schedules, BigDecimal amount) {
        WriteOffResult result = new WriteOffResult();
        BigDecimal remaining = amount;
        for (RepaySchedule s : schedules) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            // 1. 费用
            remaining = offset(s.getFee().subtract(s.getPaidFee()), remaining, paid -> {
                s.setPaidFee(s.getPaidFee().add(paid));
                result.setFee(result.getFee().add(paid));
            });
            // 2. 罚息
            remaining = offset(s.getOverdueFee(), remaining, paid -> {
                s.setOverdueFee(s.getOverdueFee().subtract(paid));
                result.setOverdue(result.getOverdue().add(paid));
            });
            // 3. 利息
            remaining = offset(s.getInterest().subtract(s.getPaidInterest()), remaining, paid -> {
                s.setPaidInterest(s.getPaidInterest().add(paid));
                result.setInterest(result.getInterest().add(paid));
            });
            // 4. 税费
            remaining = offset(s.getTax().subtract(s.getPaidTax()), remaining, paid -> {
                s.setPaidTax(s.getPaidTax().add(paid));
                result.setTax(result.getTax().add(paid));
            });
            // 5. 本金
            remaining = offset(s.getPrincipal().subtract(s.getPaidPrincipal()), remaining, paid -> {
                s.setPaidPrincipal(s.getPaidPrincipal().add(paid));
                result.setPrincipal(result.getPrincipal().add(paid));
            });
            // 更新剩余应还与计划状态
            BigDecimal paidTotal = s.getPaidFee().add(s.getPaidInterest()).add(s.getPaidTax()).add(s.getPaidPrincipal());
            BigDecimal totalDue = s.getFee().add(s.getInterest()).add(s.getTax()).add(s.getPrincipal())
                .add(s.getOverdueFee());
            s.setRemainAmount(totalDue.subtract(paidTotal));
            if (s.getRemainAmount().compareTo(BigDecimal.ZERO) <= 0) {
                s.setRemainAmount(BigDecimal.ZERO);
                s.setBizStatus(RepayScheduleStatusEnum.PAID.getCode());
                s.setSettleDate(LocalDateTime.now());
            } else if (!RepayScheduleStatusEnum.OVERDUE.getCode().equals(s.getBizStatus())) {
                s.setBizStatus(RepayScheduleStatusEnum.PARTIAL.getCode());
            }
        }
        return result;
    }

    /**
     * 冲抵单项: 返回冲抵后剩余金额
     */
    private BigDecimal offset(BigDecimal wait, BigDecimal remaining, java.util.function.Consumer<BigDecimal> action) {
        if (wait.compareTo(BigDecimal.ZERO) <= 0) {
            return remaining;
        }
        BigDecimal paid = wait.min(remaining);
        if (paid.compareTo(BigDecimal.ZERO) > 0) {
            action.accept(paid);
        }
        return remaining.subtract(paid);
    }

}
