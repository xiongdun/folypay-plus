package com.folypay.risk;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.controller.RiskDashboardController;
import com.folypay.risk.domain.vo.RiskDashboardCountRow;
import com.folypay.risk.domain.vo.RiskDashboardCountVo;
import com.folypay.risk.domain.vo.RiskDashboardDailyRow;
import com.folypay.risk.domain.vo.RiskDashboardDecisionVo;
import com.folypay.risk.domain.vo.RiskDashboardPendingVo;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskAlertMapper;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import com.folypay.risk.service.RiskDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
 * 风险首页统计口径、日期边界与权限约束回归。
 */
@ExtendWith(MockitoExtension.class)
class RiskDashboardServiceTest {

    @Mock
    private RiskDecisionMapper decisionMapper;

    @Mock
    private RiskReviewTaskMapper reviewTaskMapper;

    @Mock
    private RiskAlertMapper alertMapper;

    @InjectMocks
    private RiskDashboardService dashboardService;

    @Test
    void decisionDashboardMapsResultsMonthlyCountsAndZeroFilledDailyTrend() {
        when(decisionMapper.selectDashboardResultCounts()).thenReturn(List.of(
            row(RiskResult.PASS.getCode(), 10L),
            row(RiskResult.MANUAL.getCode(), 2L),
            row("UNKNOWN", 8L)));
        when(decisionMapper.selectDashboardMonthlyCounts(any(), any())).thenReturn(List.of(
            row(RiskResult.REJECT.getCode(), 4L)));
        when(decisionMapper.selectDashboardDailyCounts(any(), any())).thenReturn(List.of(
            dailyRow(LocalDate.of(2026, 12, 5), 6L)));

        RiskDashboardDecisionVo vo = dashboardService.decision("2026-12", "2026-12-04", "2026-12-05");

        assertEquals(RiskResult.values().length, vo.getResultCounts().size());
        Map<String, Long> results = vo.getResultCounts().stream()
            .collect(java.util.stream.Collectors.toMap(RiskDashboardCountVo::getCode, RiskDashboardCountVo::getCount));
        assertEquals(10L, results.get(RiskResult.PASS.getCode()));
        assertEquals(2L, results.get(RiskResult.MANUAL.getCode()));
        assertEquals(0L, results.get(RiskResult.SUPPLEMENT.getCode()));
        assertEquals("人工复审", vo.getResultCounts().stream()
            .filter(item -> RiskResult.MANUAL.getCode().equals(item.getCode()))
            .findFirst().orElseThrow().getLabel());
        assertEquals(4L, vo.getMonthlyCounts().stream()
            .filter(item -> RiskResult.REJECT.getCode().equals(item.getCode()))
            .findFirst().orElseThrow().getCount());
        assertEquals(2, vo.getDailyTrend().size());
        assertEquals("2026-12-04", vo.getDailyTrend().get(0).getDate());
        assertEquals(0L, vo.getDailyTrend().get(0).getCount());
        assertEquals("2026-12-05", vo.getDailyTrend().get(1).getDate());
        assertEquals(6L, vo.getDailyTrend().get(1).getCount());

        ArgumentCaptor<LocalDateTime> monthBegin = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> monthEnd = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(decisionMapper).selectDashboardMonthlyCounts(monthBegin.capture(), monthEnd.capture());
        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0), monthBegin.getValue());
        assertEquals(LocalDateTime.of(2027, 1, 1, 0, 0), monthEnd.getValue());
        ArgumentCaptor<LocalDateTime> dayBegin = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> dayEnd = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(decisionMapper).selectDashboardDailyCounts(dayBegin.capture(), dayEnd.capture());
        assertEquals(LocalDateTime.of(2026, 12, 4, 0, 0), dayBegin.getValue());
        assertEquals(LocalDateTime.of(2026, 12, 6, 0, 0), dayEnd.getValue());
    }

    @Test
    void defaultRangeIsRecentFourteenDaysAndInvalidRangesAreRejected() {
        when(decisionMapper.selectDashboardResultCounts()).thenReturn(List.of());
        when(decisionMapper.selectDashboardMonthlyCounts(any(), any())).thenReturn(List.of());
        when(decisionMapper.selectDashboardDailyCounts(any(), any())).thenReturn(List.of());

        RiskDashboardDecisionVo vo = dashboardService.decision(null, null, null);
        LocalDate today = LocalDate.now();
        assertEquals(14, vo.getDailyTrend().size());
        assertEquals(today.minusDays(13).toString(), vo.getDailyTrend().getFirst().getDate());
        assertEquals(today.toString(), vo.getDailyTrend().getLast().getDate());
        ArgumentCaptor<LocalDateTime> monthBegin = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(decisionMapper).selectDashboardMonthlyCounts(monthBegin.capture(), any());
        assertEquals(YearMonth.now().atDay(1).atStartOfDay(), monthBegin.getValue());

        assertThrows(ServiceException.class, () -> dashboardService.decision("2026-13", null, null));
        assertThrows(ServiceException.class, () -> dashboardService.decision(null, "2026-12-01", null));
        assertThrows(ServiceException.class, () -> dashboardService.decision(null, "2026-12-02", "2026-12-01"));
        assertThrows(ServiceException.class, () -> dashboardService.decision(null, "2026-12-01", "2027-01-01"));
        assertEquals(31, dashboardService.decision(null, "2026-12-01", "2026-12-31").getDailyTrend().size());
    }

    @Test
    void pendingCountsReadActiveReviewAndAlertQueues() {
        when(reviewTaskMapper.countDashboardActive()).thenReturn(3L);
        when(alertMapper.countDashboardActive()).thenReturn(8L);

        assertEquals(3L, dashboardService.reviewPending().getPendingCount());
        assertEquals(8L, dashboardService.alertPending().getPendingCount());
    }

    @Test
    void dashboardControllerFollowsRiskSecurityConventions() {
        assertNotNull(RiskDashboardController.class.getAnnotation(Tag.class));
        for (Method method : RiskDashboardController.class.getDeclaredMethods()) {
            if (!method.isAnnotationPresent(GetMapping.class)) {
                continue;
            }
            SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
            assertNotNull(permission, method.getName() + " 缺少权限校验");
            assertTrue(permission.value()[0].startsWith("risk:"), method.getName() + " 权限前缀错误");
            assertNotNull(method.getAnnotation(Operation.class), method.getName() + " 缺少 OpenAPI 描述");
        }
    }

    private static RiskDashboardCountRow row(String status, long total) {
        RiskDashboardCountRow row = new RiskDashboardCountRow();
        row.setStatus(status);
        row.setTotal(total);
        return row;
    }

    private static RiskDashboardDailyRow dailyRow(LocalDate date, long total) {
        RiskDashboardDailyRow row = new RiskDashboardDailyRow();
        row.setStatDate(date);
        row.setTotal(total);
        return row;
    }
}
