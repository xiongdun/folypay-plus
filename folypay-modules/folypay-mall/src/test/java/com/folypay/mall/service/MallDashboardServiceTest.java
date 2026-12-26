package com.folypay.mall.service;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.controller.MallDashboardController;
import com.folypay.mall.domain.vo.MallDashboardCountRow;
import com.folypay.mall.domain.vo.MallDashboardCountVo;
import com.folypay.mall.domain.vo.MallDashboardDailyRow;
import com.folypay.mall.domain.vo.MallDashboardOrderVo;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.bind.annotation.GetMapping;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 商城首页统计口径、日期边界与权限约束回归。
 */
@ExtendWith(MockitoExtension.class)
class MallDashboardServiceTest {

    @Mock
    private MallOrderMapper orderMapper;

    @InjectMocks
    private MallDashboardService dashboardService;

    @Test
    void orderDashboardMapsStatusesMonthlyCountsAndZeroFilledDailyTrend() {
        when(orderMapper.selectDashboardStatusCounts()).thenReturn(List.of(
            row(OrderStatusEnum.PENDING_CREDIT.getCode(), 5L),
            row(OrderStatusEnum.REPAYING.getCode(), 3L),
            row("UNKNOWN", 7L)));
        when(orderMapper.selectDashboardMonthlyCounts(any(), any())).thenReturn(List.of(
            row(OrderStatusEnum.COMPLETED.getCode(), 2L)));
        when(orderMapper.selectDashboardDailyCounts(any(), any())).thenReturn(List.of(
            dailyRow(LocalDate.of(2026, 12, 7), 4L)));
        when(orderMapper.countDashboardPending()).thenReturn(9L);

        MallDashboardOrderVo vo = dashboardService.order("2026-12", "2026-12-06", "2026-12-07");

        assertEquals(OrderStatusEnum.values().length, vo.getStatusCounts().size());
        Map<String, Long> statuses = vo.getStatusCounts().stream()
            .collect(java.util.stream.Collectors.toMap(MallDashboardCountVo::getCode, MallDashboardCountVo::getCount));
        assertEquals(5L, statuses.get(OrderStatusEnum.PENDING_CREDIT.getCode()));
        assertEquals(3L, statuses.get(OrderStatusEnum.REPAYING.getCode()));
        assertEquals(0L, statuses.get(OrderStatusEnum.CANCELLED.getCode()));
        assertEquals("已授信/待交付", vo.getStatusCounts().stream()
            .filter(item -> OrderStatusEnum.CREDIT_APPROVED.getCode().equals(item.getCode()))
            .findFirst().orElseThrow().getLabel());
        assertEquals(2L, vo.getMonthlyCounts().stream()
            .filter(item -> OrderStatusEnum.COMPLETED.getCode().equals(item.getCode()))
            .findFirst().orElseThrow().getCount());
        assertEquals(2, vo.getDailyTrend().size());
        assertEquals("2026-12-06", vo.getDailyTrend().get(0).getDate());
        assertEquals(0L, vo.getDailyTrend().get(0).getCount());
        assertEquals("2026-12-07", vo.getDailyTrend().get(1).getDate());
        assertEquals(4L, vo.getDailyTrend().get(1).getCount());
        assertEquals(9L, vo.getPendingCount());

        ArgumentCaptor<LocalDateTime> monthBegin = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> monthEnd = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(orderMapper).selectDashboardMonthlyCounts(monthBegin.capture(), monthEnd.capture());
        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0), monthBegin.getValue());
        assertEquals(LocalDateTime.of(2027, 1, 1, 0, 0), monthEnd.getValue());
        ArgumentCaptor<LocalDateTime> dayBegin = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> dayEnd = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(orderMapper).selectDashboardDailyCounts(dayBegin.capture(), dayEnd.capture());
        assertEquals(LocalDateTime.of(2026, 12, 6, 0, 0), dayBegin.getValue());
        assertEquals(LocalDateTime.of(2026, 12, 8, 0, 0), dayEnd.getValue());
    }

    @Test
    void defaultRangeIsRecentFourteenDaysAndInvalidRangesAreRejected() {
        when(orderMapper.selectDashboardStatusCounts()).thenReturn(List.of());
        when(orderMapper.selectDashboardMonthlyCounts(any(), any())).thenReturn(List.of());
        when(orderMapper.selectDashboardDailyCounts(any(), any())).thenReturn(List.of());
        when(orderMapper.countDashboardPending()).thenReturn(0L);

        MallDashboardOrderVo vo = dashboardService.order(null, null, null);
        LocalDate today = LocalDate.now();
        assertEquals(14, vo.getDailyTrend().size());
        assertEquals(today.minusDays(13).toString(), vo.getDailyTrend().getFirst().getDate());
        assertEquals(today.toString(), vo.getDailyTrend().getLast().getDate());
        ArgumentCaptor<LocalDateTime> monthBegin = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(orderMapper).selectDashboardMonthlyCounts(monthBegin.capture(), any());
        assertEquals(YearMonth.now().atDay(1).atStartOfDay(), monthBegin.getValue());

        assertThrows(ServiceException.class, () -> dashboardService.order("2026-1", null, null));
        assertThrows(ServiceException.class, () -> dashboardService.order(null, "2026-12-01", ""));
        assertThrows(ServiceException.class, () -> dashboardService.order(null, "2026-12-02", "2026-12-01"));
        assertThrows(ServiceException.class, () -> dashboardService.order(null, "2026-12-01", "2027-01-01"));
        assertEquals(31, dashboardService.order(null, "2026-12-01", "2026-12-31").getDailyTrend().size());
    }

    @Test
    void dashboardEndpointRequiresOrderListPermission() {
        for (Method method : MallDashboardController.class.getDeclaredMethods()) {
            if (!method.isAnnotationPresent(GetMapping.class)) {
                continue;
            }
            SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
            assertNotNull(permission, method.getName() + " 缺少权限校验");
            assertEquals("mall:order:list", permission.value()[0]);
            assertTrue(method.getName().equals("order"));
        }
    }

    private static MallDashboardCountRow row(String status, long total) {
        MallDashboardCountRow row = new MallDashboardCountRow();
        row.setStatus(status);
        row.setTotal(total);
        return row;
    }

    private static MallDashboardDailyRow dailyRow(LocalDate date, long total) {
        MallDashboardDailyRow row = new MallDashboardDailyRow();
        row.setStatDate(date);
        row.setTotal(total);
        return row;
    }
}
