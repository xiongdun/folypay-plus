package com.folypay.risk.monitoring;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.core.model.ModelMonitoringReport;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.variable.VariableQualityReport;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.enums.ActionStatus;
import com.folypay.risk.enums.OutboxStatus;
import com.folypay.risk.mapper.RiskActionMapper;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** risk 业务与技术 Micrometer 指标，所有决策返回路径共用同一计时器。 */
@Component
public class RiskOperationalMetrics {

    private static final List<String> ACTIVE_REVIEW_STATUSES = List.of("PENDING", "CLAIMED", "IN_REVIEW",
        "WAITING_SUPPLEMENT", "PENDING_SECOND_REVIEW", "TIMEOUT");

    private final MeterRegistry registry;
    private final RiskOutboxEventMapper outboxMapper;
    private final RiskActionMapper actionMapper;
    private final RiskReviewTaskMapper reviewTaskMapper;

    public RiskOperationalMetrics(MeterRegistry registry, RiskOutboxEventMapper outboxMapper,
                                  RiskActionMapper actionMapper, RiskReviewTaskMapper reviewTaskMapper) {
        this.registry = registry;
        this.outboxMapper = outboxMapper;
        this.actionMapper = actionMapper;
        this.reviewTaskMapper = reviewTaskMapper;
        registerQueueGauges();
    }

    /** 成功、FAIL、WAITING_DATA、降级及异常均计入同一全量耗时分位。 */
    public void recordDecision(RemoteRiskDecisionVo result, long elapsedNanos, Throwable failure) {
        String processStatus = failure != null || result == null ? "FAIL"
            : StringUtils.blankToDefault(result.getProcessStatus(), "FAIL");
        String riskResult = result == null ? "NONE" : StringUtils.blankToDefault(result.getRiskResult(), "NONE");
        boolean degraded = result != null && StringUtils.isNotBlank(result.getDegradeCode());
        Timer.builder("risk.decision.duration")
            .description("全部风险决策耗时，包含失败、等待数据和降级")
            .publishPercentiles(0.95D, 0.99D)
            .publishPercentileHistogram()
            .register(registry)
            .record(elapsedNanos, TimeUnit.NANOSECONDS);
        Counter.builder("risk.decision.requests")
            .description("全部风险决策请求数")
            .tags("process_status", processStatus, "risk_result", riskResult, "degraded", Boolean.toString(degraded))
            .register(registry).increment();
        if (result != null && result.getRiskScore() != null) {
            DistributionSummary.builder("risk.decision.score")
                .tags("risk_grade", StringUtils.blankToDefault(result.getRiskGrade(), "UNKNOWN"))
                .register(registry).record(result.getRiskScore().doubleValue());
        }
    }

    public void recordDataSource(String provider, String dataSource, String status, long elapsedNanos) {
        String[] tags = {"provider", tag(provider), "datasource", tag(dataSource), "status", tag(status)};
        Timer.builder("risk.datasource.duration").tags(tags).register(registry)
            .record(elapsedNanos, TimeUnit.NANOSECONDS);
        Counter.builder("risk.datasource.calls").tags(tags).register(registry).increment();
    }

    public void recordStrategy(StrategyExecutionResult result) {
        if (result == null || result.primary() == null) {
            Counter.builder("risk.strategy.executions").tags("release_mode", "UNKNOWN", "outcome", "FAIL")
                .register(registry).increment();
            return;
        }
        Counter.builder("risk.strategy.executions")
            .tags("release_mode", tag(result.primary().releaseMode()), "outcome", "SUCCESS")
            .register(registry).increment();
        result.shadows().forEach(shadow -> {
            if (shadow.differentFromChampion()) {
                Counter.builder("risk.strategy.shadow.differences")
                    .tags("release_mode", tag(shadow.result().releaseMode())).register(registry).increment();
            }
        });
    }

    public void recordReleaseOperation(String operation) {
        Counter.builder("risk.strategy.release.operations").tags("operation", tag(operation))
            .register(registry).increment();
    }

    public void recordVariableValues(int total, int missing) {
        Counter.builder("risk.variable.values").tags("state", "PRESENT").register(registry)
            .increment(Math.max(0, total - missing));
        Counter.builder("risk.variable.values").tags("state", "MISSING").register(registry)
            .increment(Math.max(0, missing));
    }

    public void recordVariableQuality(VariableQualityReport report) {
        recordRatio("risk.variable.quality.ratio", report.variableCode(), "null", report.nullRate());
        recordRatio("risk.variable.quality.ratio", report.variableCode(), "stale", report.staleRate());
        recordRatio("risk.variable.quality.ratio", report.variableCode(), "outlier", report.outlierRate());
        recordRatio("risk.variable.quality.psi", report.variableCode(), "psi", report.psi());
        report.alerts().forEach(alert -> Counter.builder("risk.variable.quality.alerts")
            .tags("variable", tag(report.variableCode()), "alert", tag(alert)).register(registry).increment());
    }

    public void recordModelInvocation(String modelCode, String status, long elapsedNanos) {
        String[] tags = {"model", tag(modelCode), "status", tag(status)};
        Timer.builder("risk.model.duration").tags(tags).register(registry).record(elapsedNanos, TimeUnit.NANOSECONDS);
        Counter.builder("risk.model.invocations").tags(tags).register(registry).increment();
    }

    public void recordModelMonitoring(ModelMonitoringReport report) {
        DistributionSummary.builder("risk.model.score.psi")
            .tags("model_version", String.valueOf(report.modelVersionId())).register(registry)
            .record(report.scorePsi().doubleValue());
        DistributionSummary.builder("risk.model.input.missing.ratio")
            .tags("model_version", String.valueOf(report.modelVersionId())).register(registry)
            .record(report.inputMissingRate().doubleValue());
        report.alerts().forEach(alert -> Counter.builder("risk.model.monitoring.alerts")
            .tags("model_version", String.valueOf(report.modelVersionId()), "alert", tag(alert))
            .register(registry).increment());
    }

    public void recordEventReceipt(String status) {
        Counter.builder("risk.event.receipts").tags("status", tag(status)).register(registry).increment();
    }

    public void recordAction(RiskAction action) {
        if (action != null) {
            Counter.builder("risk.action.receipts")
                .tags("status", tag(action.getActionStatus()), "reconcile_status", tag(action.getReconcileStatus()))
                .register(registry).increment();
        }
    }

    private void recordRatio(String name, String variable, String kind, BigDecimal value) {
        if (value != null) {
            DistributionSummary.builder(name).tags("variable", tag(variable), "kind", kind)
                .register(registry).record(value.doubleValue());
        }
    }

    private void registerQueueGauges() {
        for (OutboxStatus status : OutboxStatus.values()) {
            Gauge.builder("risk.outbox.backlog", () -> countOutbox(status.getCode()))
                .tags("status", status.getCode()).register(registry);
        }
        Gauge.builder("risk.outbox.oldest.seconds", this::oldestOutboxSeconds).register(registry);
        for (ActionStatus status : ActionStatus.values()) {
            Gauge.builder("risk.action.backlog", () -> countAction(status.getCode()))
                .tags("status", status.getCode()).register(registry);
        }
        Gauge.builder("risk.action.reconcile.mismatches",
            () -> countActionByReconcile("MISMATCHED")).register(registry);
        for (String status : ACTIVE_REVIEW_STATUSES) {
            Gauge.builder("risk.review.queue", () -> countReview(status)).tags("status", status).register(registry);
        }
        Gauge.builder("risk.review.queue.oldest.seconds", this::oldestReviewSeconds).register(registry);
        Gauge.builder("risk.review.override.tasks", () -> safeCount(() -> reviewTaskMapper.selectCount(
            Wrappers.<RiskReviewTask>lambdaQuery().eq(RiskReviewTask::getOverrideFlag, "Y")))).register(registry);
    }

    private double countOutbox(String status) {
        return safeCount(() -> outboxMapper.selectCount(Wrappers.<RiskOutboxEvent>lambdaQuery()
            .eq(RiskOutboxEvent::getPublishStatus, status)));
    }

    private double oldestOutboxSeconds() {
        try {
            RiskOutboxEvent event = outboxMapper.selectOne(Wrappers.<RiskOutboxEvent>lambdaQuery()
                .in(RiskOutboxEvent::getPublishStatus, OutboxStatus.PENDING.getCode(), OutboxStatus.FAIL.getCode())
                .orderByAsc(RiskOutboxEvent::getCreateTime).last("limit 1"));
            return ageSeconds(event == null ? null : event.getCreateTime());
        } catch (RuntimeException exception) {
            return Double.NaN;
        }
    }

    private double countAction(String status) {
        return safeCount(() -> actionMapper.selectCount(Wrappers.<RiskAction>lambdaQuery()
            .eq(RiskAction::getActionStatus, status)));
    }

    private double countActionByReconcile(String status) {
        return safeCount(() -> actionMapper.selectCount(Wrappers.<RiskAction>lambdaQuery()
            .eq(RiskAction::getReconcileStatus, status)));
    }

    private double countReview(String status) {
        return safeCount(() -> reviewTaskMapper.selectCount(Wrappers.<RiskReviewTask>lambdaQuery()
            .eq(RiskReviewTask::getTaskStatus, status)));
    }

    private double oldestReviewSeconds() {
        try {
            RiskReviewTask task = reviewTaskMapper.selectOne(Wrappers.<RiskReviewTask>lambdaQuery()
                .in(RiskReviewTask::getTaskStatus, ACTIVE_REVIEW_STATUSES)
                .orderByAsc(RiskReviewTask::getCreateTime).last("limit 1"));
            return ageSeconds(task == null ? null : task.getCreateTime());
        } catch (RuntimeException exception) {
            return Double.NaN;
        }
    }

    private double ageSeconds(LocalDateTime createdTime) {
        return createdTime == null ? 0D : Math.max(0D, Duration.between(createdTime, LocalDateTime.now()).toSeconds());
    }

    private double safeCount(java.util.function.Supplier<Long> query) {
        try {
            Long count = query.get();
            return count == null ? 0D : count.doubleValue();
        } catch (RuntimeException exception) {
            return Double.NaN;
        }
    }

    private String tag(String value) {
        return StringUtils.blankToDefault(value, "UNKNOWN");
    }
}
