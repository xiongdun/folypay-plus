package com.folypay.credit.admin.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.admin.domain.bo.CreditCollectionQueueQueryBo;
import com.folypay.credit.admin.domain.vo.CreditDashboardCountRow;
import com.folypay.credit.admin.domain.vo.CreditDashboardCountVo;
import com.folypay.credit.admin.domain.vo.CreditDashboardDailyRow;
import com.folypay.credit.admin.domain.vo.CreditDashboardDailyVo;
import com.folypay.credit.admin.domain.vo.CreditDashboardLoanVo;
import com.folypay.credit.admin.domain.vo.CreditDashboardPendingVo;
import com.folypay.credit.admin.mapper.CreditCollectionAdminMapper;
import com.folypay.credit.enums.LoanBizStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端首页只读统计：仅复用各业务现有权限对应的查询口径与数据范围。
 */
@Service
@RequiredArgsConstructor
public class CreditDashboardService {

    private static final int DEFAULT_RANGE_DAYS = 14;
    private static final int MAX_RANGE_DAYS = 31;

    private final LoanApplyMapper loanApplyMapper;
    private final CreditApplyMapper creditApplyMapper;
    private final CreditCollectionAdminMapper collectionAdminMapper;

    public CreditDashboardLoanVo loan(String month, String beginDate, String endDate) {
        YearMonth targetMonth = parseMonth(month);
        LocalDate[] range = parseRange(beginDate, endDate);
        LocalDate begin = range[0];
        LocalDate end = range[1];

        Map<String, Long> statusCounts = toCountMap(loanApplyMapper.selectDashboardStatusCounts());
        Map<String, Long> monthlyCounts = toCountMap(loanApplyMapper.selectDashboardMonthlyCounts(
            targetMonth.atDay(1).atStartOfDay(), targetMonth.plusMonths(1).atDay(1).atStartOfDay()));
        Map<LocalDate, Long> dailyCounts = toDailyMap(loanApplyMapper.selectDashboardDailyCounts(
            begin.atStartOfDay(), end.plusDays(1).atStartOfDay()));

        CreditDashboardLoanVo vo = new CreditDashboardLoanVo();
        vo.setStatusCounts(statusItems(statusCounts));
        vo.setMonthlyCounts(statusItems(monthlyCounts));
        vo.setDailyTrend(dailyItems(begin, end, dailyCounts));
        vo.setPendingLoanCount(loanApplyMapper.countDashboardPending());
        return vo;
    }

    public CreditDashboardPendingVo intakePending() {
        return CreditDashboardPendingVo.of(creditApplyMapper.countDashboardIntakePending());
    }

    public CreditDashboardPendingVo grantPending() {
        return CreditDashboardPendingVo.of(creditApplyMapper.countDashboardGrantPending());
    }

    public CreditDashboardPendingVo collectionPending() {
        return CreditDashboardPendingVo.of(collectionAdminMapper.countQueue(new CreditCollectionQueueQueryBo()));
    }

    private static List<CreditDashboardCountVo> statusItems(Map<String, Long> counts) {
        return Arrays.stream(LoanBizStatusEnum.values())
            .map(status -> {
                CreditDashboardCountVo item = new CreditDashboardCountVo();
                item.setCode(status.getCode());
                item.setLabel(status.getLabel());
                item.setCount(counts.getOrDefault(status.getCode(), 0L));
                return item;
            })
            .toList();
    }

    private static List<CreditDashboardDailyVo> dailyItems(LocalDate begin, LocalDate end,
                                                           Map<LocalDate, Long> counts) {
        return begin.datesUntil(end.plusDays(1))
            .map(date -> {
                CreditDashboardDailyVo item = new CreditDashboardDailyVo();
                item.setDate(date.toString());
                item.setCount(counts.getOrDefault(date, 0L));
                return item;
            })
            .toList();
    }

    private static Map<String, Long> toCountMap(List<CreditDashboardCountRow> rows) {
        Map<String, Long> result = new HashMap<>();
        if (rows == null) {
            return result;
        }
        for (CreditDashboardCountRow row : rows) {
            if (StringUtils.isNotBlank(row.getStatus()) && row.getTotal() != null) {
                result.put(row.getStatus(), row.getTotal());
            }
        }
        return result;
    }

    private static Map<LocalDate, Long> toDailyMap(List<CreditDashboardDailyRow> rows) {
        Map<LocalDate, Long> result = new HashMap<>();
        if (rows == null) {
            return result;
        }
        for (CreditDashboardDailyRow row : rows) {
            if (row.getStatDate() != null && row.getTotal() != null) {
                result.put(row.getStatDate(), row.getTotal());
            }
        }
        return result;
    }

    private static YearMonth parseMonth(String month) {
        if (StringUtils.isBlank(month)) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException exception) {
            throw new ServiceException("月份格式必须为 YYYY-MM");
        }
    }

    private static LocalDate[] parseRange(String beginDate, String endDate) {
        boolean beginBlank = StringUtils.isBlank(beginDate);
        boolean endBlank = StringUtils.isBlank(endDate);
        if (beginBlank && endBlank) {
            LocalDate end = LocalDate.now();
            return new LocalDate[] {end.minusDays(DEFAULT_RANGE_DAYS - 1L), end};
        }
        if (beginBlank || endBlank) {
            throw new ServiceException("开始日期和结束日期必须同时提供");
        }
        LocalDate begin;
        LocalDate end;
        try {
            begin = LocalDate.parse(beginDate.trim());
            end = LocalDate.parse(endDate.trim());
        } catch (DateTimeParseException exception) {
            throw new ServiceException("日期格式必须为 YYYY-MM-DD");
        }
        if (end.isBefore(begin)) {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(begin, end) + 1 > MAX_RANGE_DAYS) {
            throw new ServiceException("日期区间最长 " + MAX_RANGE_DAYS + " 天");
        }
        return new LocalDate[] {begin, end};
    }
}
