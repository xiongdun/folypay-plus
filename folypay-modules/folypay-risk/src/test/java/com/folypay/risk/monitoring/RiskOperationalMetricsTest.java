package com.folypay.risk.monitoring;

import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.core.model.ModelMonitoringReport;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.strategy.StrategyRunResult;
import com.folypay.risk.core.variable.VariableQualityReport;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.mapper.RiskActionMapper;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import com.folypay.risk.service.DecisionApplicationService;
import com.folypay.risk.support.DecisionTestFixture;
import com.folypay.risk.support.InMemoryRiskDecisionService;
import io.micrometer.core.instrument.Timer;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 离线故障注入与 Prometheus 全量指标契约。 */
class RiskOperationalMetricsTest {

    private final RiskOutboxEventMapper outboxMapper = mock(RiskOutboxEventMapper.class);
    private final RiskActionMapper actionMapper = mock(RiskActionMapper.class);
    private final RiskReviewTaskMapper reviewMapper = mock(RiskReviewTaskMapper.class);
    private final PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
    private final RiskOperationalMetrics metrics = new RiskOperationalMetrics(registry, outboxMapper, actionMapper, reviewMapper);

    @Test
    void fullP99IncludesInjectedFailureWaitingDataAndDegradedRequest() {
        DecisionTestFixture fixture = new DecisionTestFixture(new InMemoryRiskDecisionService());
        DecisionApplicationService application = fixture.applicationService(context -> {
            throw new IllegalStateException("injected datasource timeout");
        });
        ReflectionTestUtils.setField(application, "operationalMetrics", metrics);
        RemoteRiskDecisionVo failure = application.evaluate(DecisionTestFixture.request("REQ-METRIC-FAIL"));
        assertEquals("FAIL", failure.getProcessStatus());

        RemoteRiskDecisionVo success = response("SUCCESS", "PASS", null);
        RemoteRiskDecisionVo waiting = response("WAITING_DATA", "SUPPLEMENT", null);
        RemoteRiskDecisionVo degraded = response("SUCCESS", "PASS", "DATA_SOURCE_TIMEOUT");
        metrics.recordDecision(success, TimeUnit.MILLISECONDS.toNanos(10), null);
        metrics.recordDecision(waiting, TimeUnit.MILLISECONDS.toNanos(1500), null);
        metrics.recordDecision(degraded, TimeUnit.MILLISECONDS.toNanos(2500), null);

        Timer timer = registry.find("risk.decision.duration").timer();
        assertEquals(4L, timer.count(), "FAIL、WAITING_DATA、降级和成功必须进入同一计时器");
        assertTrue(timer.percentile(0.99D, TimeUnit.SECONDS) > 1D, "全量P99必须包含失败与等待长尾");
        assertEquals(1D, registry.get("risk.decision.requests").tags("process_status", "FAIL").counter().count());
        assertEquals(1D, registry.get("risk.decision.requests").tags("process_status", "WAITING_DATA").counter().count());
        assertEquals(1D, registry.get("risk.decision.requests").tags("degraded", "true").counter().count());
        assertTrue(registry.scrape().contains("risk_decision_duration_seconds_bucket"));
    }

    @Test
    void everyTechnicalAndOperationalFamilyIsVisible() {
        when(outboxMapper.selectCount(any())).thenReturn(2L);
        when(actionMapper.selectCount(any())).thenReturn(3L);
        when(reviewMapper.selectCount(any())).thenReturn(4L);
        metrics.recordDataSource("provider-a", "bureau", "TIMEOUT", TimeUnit.MILLISECONDS.toNanos(800));
        metrics.recordStrategy(new StrategyExecutionResult(new StrategyRunResult(1L, 2L, "V1", "hash", "GRAY",
            List.of("rule-1")), List.of()));
        metrics.recordReleaseOperation("ROLLBACK");
        metrics.recordVariableValues(10, 2);
        metrics.recordVariableQuality(new VariableQualityReport("age", "V1", 10, List.of(),
            new BigDecimal("0.2"), BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("0.1"), List.of("NULL_RATE_EXCEEDED"), false));
        metrics.recordModelInvocation("scorecard", "FAIL", TimeUnit.MILLISECONDS.toNanos(500));
        metrics.recordModelMonitoring(new ModelMonitoringReport(2L, new BigDecimal("0.2"), new BigDecimal("0.1"),
            10, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
            List.of("SCORE_PSI_EXCEEDED"), true));
        metrics.recordEventReceipt("DUPLICATE");
        RiskAction action = new RiskAction();
        action.setActionStatus("FAILED");
        action.setReconcileStatus("MISMATCHED");
        metrics.recordAction(action);

        String scrape = registry.scrape();
        for (String family : List.of("risk_datasource_calls_total", "risk_strategy_executions_total",
            "risk_strategy_release_operations_total", "risk_variable_values_total", "risk_variable_quality_alerts_total",
            "risk_model_invocations_total", "risk_model_monitoring_alerts_total", "risk_event_receipts_total",
            "risk_action_receipts_total", "risk_outbox_backlog", "risk_action_backlog", "risk_review_queue")) {
            assertTrue(scrape.contains(family), family + "未出现在Prometheus输出");
        }
    }

    private RemoteRiskDecisionVo response(String processStatus, String riskResult, String degradeCode) {
        RemoteRiskDecisionVo response = new RemoteRiskDecisionVo();
        response.setProcessStatus(processStatus);
        response.setRiskResult(riskResult);
        response.setDegradeCode(degradeCode);
        return response;
    }
}
