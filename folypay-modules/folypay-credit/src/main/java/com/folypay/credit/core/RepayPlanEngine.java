package com.folypay.credit.core;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.enums.RepayScheduleStatusEnum;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 计息与还款计划生成引擎
 * 支持: 等额本息/等额本金/先息后本/随借随还, 金额两位小数, 末期尾差调整
 * 日利率=年利率/360, 月利率=年利率/12
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Component
public class RepayPlanEngine {

    private static final int MONTHS_OF_YEAR = 12;
    private static final int DAYS_OF_YEAR = 360;
    private static final int RATE_SCALE = 10;

    /**
     * 根据用信合同生成还款计划与汇总金额
     *
     * @param contract 用信合同(本金/利率/期数/还款方式/放款时间)
     * @param taxRate  IVA税率(小数, 无则按0)
     * @param feeRate  服务手续费率(小数, 无则按0)
     * @author xiongdun
     * @since 2026/12/12
     */
    public RepayPlanResult generate(LoanContract contract, BigDecimal taxRate, BigDecimal feeRate) {
        BigDecimal tax = taxRate == null ? BigDecimal.ZERO : taxRate;
        BigDecimal fee = feeRate == null ? BigDecimal.ZERO : feeRate;
        String method = contract.getRepayMethod();
        return switch (method) {
            case "EQUAL_INSTALLMENT" -> equalInstallment(contract, tax, fee);
            case "EQUAL_PRINCIPAL" -> equalPrincipal(contract, tax, fee);
            case "INTEREST_FIRST" -> interestFirst(contract, tax, fee);
            case "DAILY" -> daily(contract, tax, fee);
            default -> throw new ServiceException("不支持的还款方式:" + method);
        };
    }

    /**
     * 等额本息: 每期还款额相同, 本金递增利息递减
     */
    private RepayPlanResult equalInstallment(LoanContract c, BigDecimal taxRate, BigDecimal feeRate) {
        BigDecimal principal = c.getPrincipal();
        int n = c.getLoanTerm();
        BigDecimal monthRate = monthRate(c.getInterestRate());
        BigDecimal payment;
        if (monthRate.compareTo(BigDecimal.ZERO) == 0) {
            payment = principal.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
        } else {
            BigDecimal factor = monthRate.add(BigDecimal.ONE).pow(n);
            payment = principal.multiply(monthRate).multiply(factor)
                .divide(factor.subtract(BigDecimal.ONE), 2, RoundingMode.HALF_UP);
        }
        List<RepaySchedule> schedules = new ArrayList<>();
        BigDecimal remaining = principal;
        for (int i = 1; i <= n; i++) {
            BigDecimal interest = remaining.multiply(monthRate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal principalPart = payment.subtract(interest).setScale(2, RoundingMode.HALF_UP);
            if (i == n) {
                principalPart = remaining;
            }
            remaining = remaining.subtract(principalPart);
            schedules.add(buildSchedule(c, i, principalPart, interest, taxRate, feeRate));
        }
        return result(schedules);
    }

    /**
     * 等额本金: 每期本金相同, 利息随剩余本金递减
     */
    private RepayPlanResult equalPrincipal(LoanContract c, BigDecimal taxRate, BigDecimal feeRate) {
        BigDecimal principal = c.getPrincipal();
        int n = c.getLoanTerm();
        BigDecimal monthRate = monthRate(c.getInterestRate());
        BigDecimal principalPart = principal.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
        List<RepaySchedule> schedules = new ArrayList<>();
        BigDecimal remaining = principal;
        for (int i = 1; i <= n; i++) {
            BigDecimal interest = remaining.multiply(monthRate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal pp = (i == n) ? remaining : principalPart;
            remaining = remaining.subtract(pp);
            schedules.add(buildSchedule(c, i, pp, interest, taxRate, feeRate));
        }
        return result(schedules);
    }

    /**
     * 先息后本: 每期还息, 末期还本
     */
    private RepayPlanResult interestFirst(LoanContract c, BigDecimal taxRate, BigDecimal feeRate) {
        BigDecimal principal = c.getPrincipal();
        int n = c.getLoanTerm();
        BigDecimal monthRate = monthRate(c.getInterestRate());
        List<RepaySchedule> schedules = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            BigDecimal interest = principal.multiply(monthRate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal pp = (i == n) ? principal : BigDecimal.ZERO;
            schedules.add(buildSchedule(c, i, pp, interest, taxRate, feeRate));
        }
        return result(schedules);
    }

    /**
     * 随借随还: 按日计息, 到期一次性还本付息
     */
    private RepayPlanResult daily(LoanContract c, BigDecimal taxRate, BigDecimal feeRate) {
        BigDecimal principal = c.getPrincipal();
        int days = c.getLoanTerm();
        BigDecimal dayRate = c.getInterestRate().divide(BigDecimal.valueOf(DAYS_OF_YEAR), RATE_SCALE, RoundingMode.HALF_UP);
        BigDecimal interest = principal.multiply(dayRate).multiply(BigDecimal.valueOf(days))
            .setScale(2, RoundingMode.HALF_UP);
        List<RepaySchedule> schedules = new ArrayList<>();
        schedules.add(buildSchedule(c, 1, principal, interest, taxRate, feeRate));
        return result(schedules);
    }

    /**
     * 构建单期还款计划(含税费/费用/剩余应还/到期日)
     */
    private RepaySchedule buildSchedule(LoanContract c, int period, BigDecimal principalPart,
                                        BigDecimal interest, BigDecimal taxRate, BigDecimal feeRate) {
        RepaySchedule s = new RepaySchedule();
        s.setLoanContractId(c.getLoanContractId());
        s.setCreditContractId(c.getCreditContractId());
        s.setPeriod(period);
        s.setPrincipal(principalPart);
        s.setInterest(interest);
        BigDecimal tax = interest.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = principalPart.multiply(feeRate).setScale(2, RoundingMode.HALF_UP);
        s.setTax(tax);
        s.setFee(fee);
        s.setOverdueFee(BigDecimal.ZERO);
        s.setPaidPrincipal(BigDecimal.ZERO);
        s.setPaidInterest(BigDecimal.ZERO);
        s.setPaidFee(BigDecimal.ZERO);
        s.setPaidTax(BigDecimal.ZERO);
        s.setRemainAmount(principalPart.add(interest).add(fee).add(tax));
        LocalDateTime base = c.getDisburseTime() == null ? LocalDateTime.now() : c.getDisburseTime();
        s.setDueDate(StringUtils.equals("DAILY", c.getRepayMethod()) ? base.plusDays(c.getLoanTerm()) : base.plusMonths(period));
        s.setBizStatus(RepayScheduleStatusEnum.NOT_DUE.getCode());
        return s;
    }

    /**
     * 汇总计划的总利息/总税/总费/本息费税合计
     */
    private RepayPlanResult result(List<RepaySchedule> schedules) {
        RepayPlanResult r = new RepayPlanResult();
        r.setSchedules(schedules);
        BigDecimal interest = BigDecimal.ZERO, tax = BigDecimal.ZERO, fee = BigDecimal.ZERO, principal = BigDecimal.ZERO;
        for (RepaySchedule s : schedules) {
            interest = interest.add(s.getInterest());
            tax = tax.add(s.getTax());
            fee = fee.add(s.getFee());
            principal = principal.add(s.getPrincipal());
        }
        BigDecimal totalCost = interest.add(tax).add(fee);
        r.setTotalInterest(interest);
        r.setTotalTax(tax);
        r.setTotalFee(fee);
        r.setTotalCost(totalCost);
        r.setTotalAmount(principal.add(totalCost));
        r.setCatRate(calculateCat(principal, schedules, totalCost));
        return r;
    }

    /**
     * 按现金流折现求解月 IRR 后年化得到 CAT；费用、税费与利息全部进入口径。
     */
    private BigDecimal calculateCat(BigDecimal principal, List<RepaySchedule> schedules, BigDecimal totalCost) {
        if (principal == null || principal.signum() <= 0 || schedules == null || schedules.isEmpty()
            || totalCost == null || totalCost.signum() <= 0) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        int periods = schedules.size();
        double low = 0d;
        double high = 10d;
        for (int i = 0; i < 100; i++) {
            double mid = (low + high) / 2d;
            if (npv(principal, schedules, periods, mid) > 0) {
                high = mid;
            } else {
                low = mid;
            }
        }
        double monthly = (low + high) / 2d;
        double annual = Math.pow(1d + monthly, MONTHS_OF_YEAR) - 1d;
        if (!Double.isFinite(annual) || annual < 0) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(annual).setScale(6, RoundingMode.HALF_UP);
    }

    private double npv(BigDecimal principal, List<RepaySchedule> schedules, int periods, double monthlyRate) {
        double present = principal.doubleValue();
        for (int index = 0; index < periods; index++) {
            BigDecimal payment = schedules.get(index).getRemainAmount();
            if (payment == null) {
                continue;
            }
            present -= payment.doubleValue() / Math.pow(1d + monthlyRate, index + 1);
        }
        return present;
    }

    private BigDecimal monthRate(BigDecimal yearRate) {
        return yearRate.divide(BigDecimal.valueOf(MONTHS_OF_YEAR), RATE_SCALE, RoundingMode.HALF_UP);
    }

}
