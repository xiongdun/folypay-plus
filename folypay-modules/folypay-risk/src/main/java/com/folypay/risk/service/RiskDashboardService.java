package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.vo.RiskDashboardCountRow;
import com.folypay.risk.domain.vo.RiskDashboardCountVo;
import com.folypay.risk.domain.vo.RiskDashboardDailyRow;
import com.folypay.risk.domain.vo.RiskDashboardDailyVo;
import com.folypay.risk.domain.vo.RiskDashboardDecisionVo;
import com.folypay.risk.domain.vo.RiskDashboardPendingVo;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskAlertMapper;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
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
 * 管理端首页风险只读统计。
 */
@Service
@RequiredArgsConstructor
public class RiskDashboardService {

    private static final int DEFAULT_RANGE_DAYS = 14;
    private static final int MAX_RANGE_DAYS = 31;

    private final RiskDecisionMapper decisionMapper;
    private final RiskReviewTaskMapper reviewTaskMapper;
    private final RiskAlertMapper alertMapper;

    public RiskDashboardDecisionVo decision(String month, String beginDate, String endDate) {
        YearMonth targetMonth = parseMonth(month);
        LocalDate[] range = parseRange(beginDate, endDate);
        LocalDate begin = range[0];
        LocalDate end = range[1];

        Map<String, Long> resultCounts = toCountMap(decisionMapper.selectDashboardResultCounts());
        Map<String, Long> monthlyCounts = toCountMap(decisionMapper.selectDashboardMonthlyCounts(
            targetMonth.atDay(1).atStartOfDay(), targetMonth.plusMonths(1).atDay(1).atStartOfDay()));
        Map<LocalDate, Long> dailyCounts = toDailyMap(decisionMapper.selectDashboardDailyCounts(
            begin.atStartOfDay(), end.plusDays(1).atStartOfDay()));

        RiskDashboardDecisionVo vo = new RiskDashboardDecisionVo();
        vo.setResultCounts(resultItems(resultCounts));
        vo.setMonthlyCounts(resultItems(monthlyCounts));
        vo.setDailyTrend(dailyItems(begin, end, dailyCounts));
        return vo;
    }

    public RiskDashboardPendingVo reviewPending() {
        return RiskDashboardPendingVo.of(reviewTaskMapper.countDashboardActive());
    }

    public RiskDashboardPendingVo alertPending() {
        return RiskDashboardPendingVo.of(alertMapper.countDashboardActive());
    }

    private static List<RiskDashboardCountVo> resultItems(Map<String, Long> counts) {
        return Arrays.stream(RiskResult.values())
            .map(result -> {
                RiskDashboardCountVo item = new RiskDashboardCountVo();
                item.setCode(result.getCode());
                item.setLabel(result.getLabel());
                item.setCount(counts.getOrDefault(result.getCode(), 0L));
                return item;
            })
            .toList();
    }

    private static List<RiskDashboardDailyVo> dailyItems(LocalDate begin, LocalDate end,
                                                         Map<LocalDate, Long> counts) {
        return begin.datesUntil(end.plusDays(1))
            .map(date -> {
                RiskDashboardDailyVo item = new RiskDashboardDailyVo();
                item.setDate(date.toString());
                item.setCount(counts.getOrDefault(date, 0L));
                return item;
            })
            .toList();
    }

    private static Map<String, Long> toCountMap(List<RiskDashboardCountRow> rows) {
        Map<String, Long> result = new HashMap<>();
        if (rows == null) {
            return result;
        }
        for (RiskDashboardCountRow row : rows) {
            if (StringUtils.isNotBlank(row.getStatus()) && row.getTotal() != null) {
                result.put(row.getStatus(), row.getTotal());
            }
        }
        return result;
    }

    private static Map<LocalDate, Long> toDailyMap(List<RiskDashboardDailyRow> rows) {
        Map<LocalDate, Long> result = new HashMap<>();
        if (rows == null) {
            return result;
        }
        for (RiskDashboardDailyRow row : rows) {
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
