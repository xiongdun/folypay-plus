package com.folypay.mall.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.mall.domain.vo.MallDashboardCountRow;
import com.folypay.mall.domain.vo.MallDashboardCountVo;
import com.folypay.mall.domain.vo.MallDashboardDailyRow;
import com.folypay.mall.domain.vo.MallDashboardDailyVo;
import com.folypay.mall.domain.vo.MallDashboardOrderVo;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallOrderMapper;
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
 * 管理端首页商城只读统计，状态口径与订单列表保持一致。
 */
@Service
@RequiredArgsConstructor
public class MallDashboardService {

    private static final int DEFAULT_RANGE_DAYS = 14;
    private static final int MAX_RANGE_DAYS = 31;

    private final MallOrderMapper orderMapper;

    public MallDashboardOrderVo order(String month, String beginDate, String endDate) {
        YearMonth targetMonth = parseMonth(month);
        LocalDate[] range = parseRange(beginDate, endDate);
        LocalDate begin = range[0];
        LocalDate end = range[1];

        Map<String, Long> statusCounts = toCountMap(orderMapper.selectDashboardStatusCounts());
        Map<String, Long> monthlyCounts = toCountMap(orderMapper.selectDashboardMonthlyCounts(
            targetMonth.atDay(1).atStartOfDay(), targetMonth.plusMonths(1).atDay(1).atStartOfDay()));
        Map<LocalDate, Long> dailyCounts = toDailyMap(orderMapper.selectDashboardDailyCounts(
            begin.atStartOfDay(), end.plusDays(1).atStartOfDay()));

        MallDashboardOrderVo vo = new MallDashboardOrderVo();
        vo.setStatusCounts(statusItems(statusCounts));
        vo.setMonthlyCounts(statusItems(monthlyCounts));
        vo.setDailyTrend(dailyItems(begin, end, dailyCounts));
        vo.setPendingCount(orderMapper.countDashboardPending());
        return vo;
    }

    private static List<MallDashboardCountVo> statusItems(Map<String, Long> counts) {
        return Arrays.stream(OrderStatusEnum.values())
            .map(status -> {
                MallDashboardCountVo item = new MallDashboardCountVo();
                item.setCode(status.getCode());
                item.setLabel(status.getLabel());
                item.setCount(counts.getOrDefault(status.getCode(), 0L));
                return item;
            })
            .toList();
    }

    private static List<MallDashboardDailyVo> dailyItems(LocalDate begin, LocalDate end,
                                                         Map<LocalDate, Long> counts) {
        return begin.datesUntil(end.plusDays(1))
            .map(date -> {
                MallDashboardDailyVo item = new MallDashboardDailyVo();
                item.setDate(date.toString());
                item.setCount(counts.getOrDefault(date, 0L));
                return item;
            })
            .toList();
    }

    private static Map<String, Long> toCountMap(List<MallDashboardCountRow> rows) {
        Map<String, Long> result = new HashMap<>();
        if (rows == null) {
            return result;
        }
        for (MallDashboardCountRow row : rows) {
            if (StringUtils.isNotBlank(row.getStatus()) && row.getTotal() != null) {
                result.put(row.getStatus(), row.getTotal());
            }
        }
        return result;
    }

    private static Map<LocalDate, Long> toDailyMap(List<MallDashboardDailyRow> rows) {
        Map<LocalDate, Long> result = new HashMap<>();
        if (rows == null) {
            return result;
        }
        for (MallDashboardDailyRow row : rows) {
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
