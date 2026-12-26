package com.folypay.risk.service;

import com.folypay.risk.config.properties.RiskOperationsProperties;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.domain.bo.FunnelDashboardQueryBo;
import com.folypay.risk.domain.vo.FunnelDashboardVo;
import com.folypay.risk.domain.vo.FunnelStageVo;
import com.folypay.risk.domain.vo.FunnelTrendPointVo;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskFunnelDashboardServiceTest {

    @Mock
    private RiskDecisionMapper decisionMapper;
    @Mock
    private RiskReviewTaskMapper reviewTaskMapper;

    @Test
    void shouldAggregateFunnelByProductChannelStoreVersionAndTrend() {
        LocalDateTime day1 = LocalDateTime.of(2026, 12, 1, 10, 0);
        LocalDateTime day2 = LocalDateTime.of(2026, 12, 2, 11, 0);
        when(decisionMapper.selectList(any())).thenReturn(List.of(
            decision(1L, 1L, "APP", "S1", "V1", "PASS", "SUCCESS", null, 100L, day1),
            decision(2L, 1L, "APP", "S1", "V1", "REJECT", "SUCCESS", null, 300L, day1),
            decision(3L, 1L, "APP", "S2", "V2", "MANUAL", "SUCCESS", null, 200L, day2),
            decision(4L, 2L, "APP", "S1", "V1", "PASS", "SUCCESS", null, 50L, day2),
            decision(5L, 1L, "APP", "S2", "V2", "", "PROCESSING", null, null, day2),
            decision(6L, 1L, "APP", "S2", "V2", "", "FAILED", "DECISION_ERROR", 400L, day2)
        ));
        when(reviewTaskMapper.selectList(any())).thenReturn(List.of(
            reviewTask(10L, "PENDING", LocalDateTime.now().minusHours(3)),
            reviewTask(null, "WAITING_SUPPLEMENT", LocalDateTime.now().minusMinutes(10))));
        RiskOperationsProperties properties = new RiskOperationsProperties();
        properties.setReviewBacklogCountThreshold(1);
        properties.setReviewBacklogWaitMinutes(120);
        RiskFunnelDashboardService service = new RiskFunnelDashboardService(decisionMapper,
            reviewTaskMapper, properties);

        FunnelDashboardQueryBo query = new FunnelDashboardQueryBo();
        query.setFromTime(day1.minusHours(1));
        query.setToTime(day2.plusHours(1));
        query.setProductId(1L);
        FunnelDashboardVo vo = service.query(query);

        Map<String, FunnelStageVo> stages = vo.getFunnelStages().stream()
            .collect(Collectors.toMap(FunnelStageVo::getStage, Function.identity()));
        assertAll(
            () -> assertEquals(5, vo.getTotalCount()),
            () -> assertEquals(1, vo.getPassCount()),
            () -> assertEquals(1, vo.getRejectCount()),
            () -> assertEquals(1, vo.getManualCount()),
            () -> assertEquals(1, vo.getWaitingCount()),
            () -> assertEquals(1, vo.getFailedCount()),
            () -> assertEquals(new BigDecimal("0.2000"), vo.getPassRate()),
            () -> assertEquals(new BigDecimal("0.2000"), vo.getRejectRate()),
            () -> assertEquals(new BigDecimal("0.2000"), vo.getFailureRate()),
            () -> assertEquals(new BigDecimal("250.00"), vo.getAverageCostMs()),
            () -> assertEquals(5, stages.get("APPLY").getCount()),
            () -> assertEquals(new BigDecimal("0.2000"), stages.get("PASS").getRate()),
            () -> assertEquals(2, vo.getTrend().size()),
            () -> assertEquals("2026-12-01", vo.getTrend().get(0).getBucket()),
            () -> assertEquals(2, vo.getTrend().get(0).getTotalCount()),
            () -> assertEquals(new BigDecimal("0.5000"), vo.getTrend().get(0).getPassRate()),
            () -> assertEquals("2026-12-02", vo.getTrend().get(1).getBucket()),
            () -> assertEquals(3, vo.getTrend().get(1).getTotalCount()),
            () -> assertEquals(new BigDecimal("-0.5000"), vo.getTrend().get(1).getPassRateChange()),
            () -> assertEquals(2, vo.getReviewBacklog().getPendingCount()),
            () -> assertTrue(vo.getReviewBacklog().isBacklogAlert()),
            () -> assertTrue(vo.getReviewBacklog().getLongestWaitMinutes() >= 179),
            () -> assertEquals(1L, vo.getReviewBacklog().getAssigneeDistribution().get("UNASSIGNED")),
            () -> assertEquals(1L, vo.getReviewBacklog().getStatusDistribution().get("WAITING_SUPPLEMENT"))
        );

        FunnelDashboardQueryBo filtered = new FunnelDashboardQueryBo();
        filtered.setFromTime(day1.minusHours(1));
        filtered.setToTime(day2.plusHours(1));
        filtered.setProductId(1L);
        filtered.setChannel("APP");
        filtered.setStoreCode("S1");
        filtered.setStrategyVersion("V1");
        FunnelDashboardVo scoped = service.query(filtered);
        assertAll(
            () -> assertEquals(2, scoped.getTotalCount()),
            () -> assertEquals(1, scoped.getPassCount()),
            () -> assertEquals(1, scoped.getRejectCount()),
            () -> assertEquals(new BigDecimal("0.5000"), scoped.getPassRate()),
            () -> assertEquals(1, scoped.getTrend().size())
        );
    }

    private RiskDecision decision(Long id, Long productId, String channel, String store, String version,
                                  String result, String process, String error, Long cost, LocalDateTime time) {
        RiskDecision d = new RiskDecision();
        d.setDecisionId(id);
        d.setProductId(productId);
        d.setChannel(channel);
        d.setStoreCode(store);
        d.setStrategyVersion(version);
        d.setRiskResult(result);
        d.setProcessStatus(process);
        d.setErrorCode(error);
        d.setCostTime(cost);
        d.setDecisionTime(time);
        return d;
    }

    private RiskReviewTask reviewTask(Long assigneeId, String status, LocalDateTime createTime) {
        RiskReviewTask task = new RiskReviewTask();
        task.setReviewTaskId(1L);
        task.setAssigneeId(assigneeId);
        task.setTaskStatus(status);
        task.setCreateTime(createTime);
        return task;
    }
}
