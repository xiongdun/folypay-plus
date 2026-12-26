package com.folypay.credit.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.credit.admin.controller.CreditDashboardController;
import com.folypay.credit.admin.domain.bo.CreditCollectionQueueQueryBo;
import com.folypay.credit.admin.domain.vo.CreditDashboardCountRow;
import com.folypay.credit.admin.domain.vo.CreditDashboardCountVo;
import com.folypay.credit.admin.domain.vo.CreditDashboardDailyRow;
import com.folypay.credit.admin.domain.vo.CreditDashboardDailyVo;
import com.folypay.credit.admin.domain.vo.CreditDashboardLoanVo;
import com.folypay.credit.admin.mapper.CreditCollectionAdminMapper;
import com.folypay.credit.admin.service.CreditDashboardService;
import com.folypay.credit.enums.LoanBizStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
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
 * 首页统计口径、日期边界、权限约束和数据范围注解回归。
 */
@ExtendWith(MockitoExtension.class)
class CreditDashboardServiceTest {

    @Mock
    private LoanApplyMapper loanApplyMapper;

    @Mock
    private CreditApplyMapper creditApplyMapper;

    @Mock
    private CreditCollectionAdminMapper collectionAdminMapper;

    @InjectMocks
    private CreditDashboardService dashboardService;

    @Test
    void loanDashboardMapsStatusesMonthlyCountsAndZeroFilledDailyTrend() {
        when(loanApplyMapper.selectDashboardStatusCounts()).thenReturn(List.of(
            row(LoanBizStatusEnum.APPLYING.getCode(), 2L),
            row(LoanBizStatusEnum.TO_DISBURSE.getCode(), 1L),
            row("UNKNOWN", 9L)));
        when(loanApplyMapper.selectDashboardMonthlyCounts(any(), any())).thenReturn(List.of(
            row(LoanBizStatusEnum.DISBURSED.getCode(), 3L)));
        when(loanApplyMapper.selectDashboardDailyCounts(any(), any())).thenReturn(List.of(
            dailyRow(LocalDate.of(2026, 12, 1), 2L),
            dailyRow(LocalDate.of(2026, 12, 3), 4L)));
        when(loanApplyMapper.countDashboardPending()).thenReturn(5L);

        CreditDashboardLoanVo vo = dashboardService.loan("2026-12", "2026-12-01", "2026-12-03");

        assertEquals(LoanBizStatusEnum.values().length, vo.getStatusCounts().size());
        Map<String, Long> statusCounts = vo.getStatusCounts().stream()
            .collect(java.util.stream.Collectors.toMap(CreditDashboardCountVo::getCode, CreditDashboardCountVo::getCount));
        assertEquals(2L, statusCounts.get(LoanBizStatusEnum.APPLYING.getCode()));
        assertEquals(1L, statusCounts.get(LoanBizStatusEnum.TO_DISBURSE.getCode()));
        assertEquals(0L, statusCounts.get(LoanBizStatusEnum.SETTLED.getCode()));
        assertEquals("待放款", vo.getStatusCounts().stream()
            .filter(item -> LoanBizStatusEnum.TO_DISBURSE.getCode().equals(item.getCode()))
            .findFirst().orElseThrow().getLabel());

        assertEquals(3L, vo.getMonthlyCounts().stream()
            .filter(item -> LoanBizStatusEnum.DISBURSED.getCode().equals(item.getCode()))
            .findFirst().orElseThrow().getCount());

        List<CreditDashboardDailyVo> trend = vo.getDailyTrend();
        assertEquals(3, trend.size());
        assertEquals("2026-12-01", trend.get(0).getDate());
        assertEquals(2L, trend.get(0).getCount());
        assertEquals("2026-12-02", trend.get(1).getDate());
        assertEquals(0L, trend.get(1).getCount());
        assertEquals("2026-12-03", trend.get(2).getDate());
        assertEquals(4L, trend.get(2).getCount());
        assertEquals(5L, vo.getPendingLoanCount());

        ArgumentCaptor<LocalDateTime> monthBegin = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> monthEnd = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(loanApplyMapper).selectDashboardMonthlyCounts(monthBegin.capture(), monthEnd.capture());
        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0), monthBegin.getValue());
        assertEquals(LocalDateTime.of(2027, 1, 1, 0, 0), monthEnd.getValue());
        ArgumentCaptor<LocalDateTime> dayBegin = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> dayEnd = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(loanApplyMapper).selectDashboardDailyCounts(dayBegin.capture(), dayEnd.capture());
        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0), dayBegin.getValue());
        assertEquals(LocalDateTime.of(2026, 12, 4, 0, 0), dayEnd.getValue());
    }

    @Test
    void defaultRangeIsRecentFourteenDaysAndValidationRejectsInvalidInput() {
        when(loanApplyMapper.selectDashboardStatusCounts()).thenReturn(List.of());
        when(loanApplyMapper.selectDashboardMonthlyCounts(any(), any())).thenReturn(List.of());
        when(loanApplyMapper.selectDashboardDailyCounts(any(), any())).thenReturn(List.of());
        when(loanApplyMapper.countDashboardPending()).thenReturn(0L);

        CreditDashboardLoanVo vo = dashboardService.loan(null, null, null);
        LocalDate today = LocalDate.now();
        assertEquals(14, vo.getDailyTrend().size());
        assertEquals(today.minusDays(13).toString(), vo.getDailyTrend().getFirst().getDate());
        assertEquals(today.toString(), vo.getDailyTrend().getLast().getDate());
        ArgumentCaptor<LocalDateTime> monthBegin = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(loanApplyMapper).selectDashboardMonthlyCounts(monthBegin.capture(), any());
        assertEquals(YearMonth.now().atDay(1).atStartOfDay(), monthBegin.getValue());

        assertThrows(ServiceException.class, () -> dashboardService.loan("2026/12", null, null));
        assertThrows(ServiceException.class, () -> dashboardService.loan("2026-13", null, null));
        assertThrows(ServiceException.class, () -> dashboardService.loan(null, "2026-12-01", null));
        assertThrows(ServiceException.class, () -> dashboardService.loan(null, null, "2026-12-01"));
        assertThrows(ServiceException.class, () -> dashboardService.loan(null, "2026-12-02", "2026-12-01"));
        assertThrows(ServiceException.class, () -> dashboardService.loan(null, "2026-12-01", "2027-01-01"));
        assertThrows(ServiceException.class, () -> dashboardService.loan(null, "2026/12/01", "2026-12-02"));

        CreditDashboardLoanVo maxRange = dashboardService.loan(null, "2026-12-01", "2026-12-31");
        assertEquals(31, maxRange.getDailyTrend().size());
    }

    @Test
    void pendingCountsReuseExistingPermissionScopedQueries() {
        when(creditApplyMapper.countDashboardIntakePending()).thenReturn(4L);
        when(creditApplyMapper.countDashboardGrantPending()).thenReturn(6L);
        when(collectionAdminMapper.countQueue(any())).thenReturn(7L);

        assertEquals(4L, dashboardService.intakePending().getPendingCount());
        assertEquals(6L, dashboardService.grantPending().getPendingCount());
        assertEquals(7L, dashboardService.collectionPending().getPendingCount());

        ArgumentCaptor<CreditCollectionQueueQueryBo> queueBo = ArgumentCaptor.forClass(CreditCollectionQueueQueryBo.class);
        verify(collectionAdminMapper).countQueue(queueBo.capture());
        assertEquals(null, queueBo.getValue().getCaseStatus());
    }

    @Test
    void dashboardEndpointsArePermissionProtectedAndAggregatesKeepDataScope() throws Exception {
        for (Method method : CreditDashboardController.class.getDeclaredMethods()) {
            if (!method.isAnnotationPresent(GetMapping.class)) {
                continue;
            }
            SaCheckPermission permission = method.getAnnotation(SaCheckPermission.class);
            assertNotNull(permission, method.getName() + " 缺少权限校验");
            assertTrue(permission.value()[0].startsWith("credit:"), method.getName() + " 权限前缀错误");
        }
        for (Class<?> mapper : List.of(LoanApplyMapper.class, CreditApplyMapper.class)) {
            long dashboardMethods = 0;
            for (Method method : mapper.getDeclaredMethods()) {
                if (!method.getName().startsWith("selectDashboard")
                    && !method.getName().startsWith("countDashboard")) {
                    continue;
                }
                dashboardMethods++;
                DataPermission dataPermission = method.getAnnotation(DataPermission.class);
                assertNotNull(dataPermission, mapper.getSimpleName() + "#" + method.getName() + " 缺少数据范围");
                boolean dept = false;
                boolean owner = false;
                for (DataColumn column : dataPermission.value()) {
                    String keys = String.join(",", column.key());
                    String values = String.join(",", column.value());
                    dept |= keys.contains("deptName") && values.contains("create_dept");
                    owner |= keys.contains("userName") && values.contains("create_by");
                }
                assertTrue(dept && owner, mapper.getSimpleName() + "#" + method.getName() + " 数据范围不完整");
            }
            assertTrue(dashboardMethods > 0, mapper.getSimpleName() + " 缺少首页统计方法");
        }
    }

    private static CreditDashboardCountRow row(String status, long total) {
        CreditDashboardCountRow row = new CreditDashboardCountRow();
        row.setStatus(status);
        row.setTotal(total);
        return row;
    }

    private static CreditDashboardDailyRow dailyRow(LocalDate date, long total) {
        CreditDashboardDailyRow row = new CreditDashboardDailyRow();
        row.setStatDate(date);
        row.setTotal(total);
        return row;
    }
}
