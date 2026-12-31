package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.outbox.RiskOutboxPublisher;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.enums.OutboxStatus;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风险 Outbox 可靠投递：退避重试、死信、人工重投、重启续投与重复投递幂等保护。
 */
@Slf4j
@Service
public class RiskOutboxDispatchService {

    private static final int DEFAULT_MAX_RETRY = 10;
    private static final long BASE_BACKOFF_SECONDS = 5L;
    private static final long MAX_BACKOFF_SECONDS = 300L;
    private static final long IMMEDIATE_DISPATCH_CLOCK_SKEW_MILLIS = 5L;

    private final RiskOutboxEventMapper outboxEventMapper;
    private final RiskOutboxPublisher publisher;

    @Autowired(required = false)
    private MeterRegistry meterRegistry;

    public RiskOutboxDispatchService(RiskOutboxEventMapper outboxEventMapper, RiskOutboxPublisher publisher) {
        this.outboxEventMapper = outboxEventMapper;
        this.publisher = publisher;
    }

    /**
     * 在本地事务提交后立即投递新写入的 Outbox 事件；无事务时直接投递。
     * 投递失败仅在 Outbox 上记录退避状态，不影响已提交的业务结果。
     */
    public void dispatchAfterCommit(Long outboxId) {
        if (outboxId == null) {
            return;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()
            && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchSafely(outboxId);
                }
            });
            return;
        }
        // 活跃事务标志与可注册同步器不一致时不能静默丢给补偿任务，按无事务路径立即尝试投递。
        dispatchSafely(outboxId);
    }

    /** 立即抢占并投递单个待发布或可重试事件，复用统一成功/退避/死信状态机。 */
    public boolean dispatchEventNow(Long outboxId, LocalDateTime now) {
        if (outboxId == null) {
            return false;
        }
        LocalDateTime effectiveNow = now == null ? LocalDateTime.now() : now;
        RiskOutboxEvent event = outboxEventMapper.selectById(outboxId);
        if (event == null || !isDispatchable(event)
            || !isDue(event, effectiveNow.plusNanos(IMMEDIATE_DISPATCH_CLOCK_SKEW_MILLIS * 1_000_000L))) {
            return false;
        }
        return deliver(event, effectiveNow) == DeliveryOutcome.DELIVERED;
    }

    private boolean isDispatchable(RiskOutboxEvent event) {
        return OutboxStatus.PENDING.getCode().equals(event.getPublishStatus())
            || OutboxStatus.FAIL.getCode().equals(event.getPublishStatus());
    }

    private boolean isDue(RiskOutboxEvent event, LocalDateTime now) {
        return (event.getAvailableTime() == null || !event.getAvailableTime().isAfter(now))
            && (event.getNextRetryTime() == null || !event.getNextRetryTime().isAfter(now));
    }

    private void dispatchSafely(Long outboxId) {
        try {
            dispatchEventNow(outboxId, LocalDateTime.now());
        } catch (RuntimeException exception) {
            log.warn("风险Outbox即时投递失败,将由补偿任务或人工重投恢复,outboxId={}", outboxId, exception);
        }
    }

    /** 抢占并投递一批到期事件；失败按指数退避或转死信，不中断同批其他事件。 */
    public OutboxDispatchResult dispatchDue(LocalDateTime now, int batchSize) {
        if (batchSize <= 0) {
            throw new ServiceException("Outbox投递批次大小必须大于0");
        }
        int recovered = outboxEventMapper.recoverStuckSending(now.minusMinutes(5), now);
        List<RiskOutboxEvent> due = outboxEventMapper.selectDue(now);
        int delivered = 0;
        int failed = 0;
        int dead = 0;
        int processed = 0;
        for (RiskOutboxEvent event : due) {
            if (processed >= batchSize) {
                break;
            }
            processed++;
            switch (deliver(event, now)) {
                case DELIVERED -> delivered++;
                case DEAD -> dead++;
                case RETRY -> failed++;
                case SKIPPED -> {
                }
            }
        }
        return new OutboxDispatchResult(delivered, failed, dead, recovered);
    }

    /** 人工重投死信/失败事件并立即同步发布；复用同一事件行和编号，已成功事件拒绝重投。 */
    public RiskOutboxEvent manualReplay(Long outboxId, LocalDateTime now) {
        RiskOutboxEvent event = outboxId == null ? null : outboxEventMapper.selectById(outboxId);
        if (event == null) {
            throw new ServiceException("Outbox事件不存在: " + outboxId);
        }
        if (OutboxStatus.SUCCESS.getCode().equals(event.getPublishStatus())) {
            throw new ServiceException("已成功投递的Outbox事件不可重复重投: " + event.getEventId());
        }
        if (OutboxStatus.SENDING.getCode().equals(event.getPublishStatus())) {
            throw new ServiceException("Outbox事件正在投递中，请等待恢复或自动重试: " + event.getEventId());
        }
        if (outboxEventMapper.resetForManualReplay(outboxId, now) <= 0) {
            throw new ServiceException("Outbox事件状态冲突，无法重投: " + event.getEventId());
        }
        RiskOutboxEvent reset = outboxEventMapper.selectById(outboxId);
        if (reset == null || deliver(reset, now) == DeliveryOutcome.SKIPPED) {
            throw new ServiceException("Outbox事件状态冲突，无法重投: " + event.getEventId());
        }
        return outboxEventMapper.selectById(outboxId);
    }

    private DeliveryOutcome deliver(RiskOutboxEvent event, LocalDateTime now) {
        Integer version = event.getVersion() == null ? 0 : event.getVersion();
        if (outboxEventMapper.claim(event.getOutboxId(), version, now) <= 0) {
            return DeliveryOutcome.SKIPPED;
        }
        try {
            publisher.publish(event);
            if (outboxEventMapper.markSuccess(event.getOutboxId(), now) <= 0) {
                throw new ServiceException("Outbox成功状态保存冲突: " + event.getOutboxId());
            }
            count("delivered");
            return DeliveryOutcome.DELIVERED;
        } catch (RuntimeException exception) {
            FailureState state = failureState(event, now, exception);
            outboxEventMapper.markFailure(event.getOutboxId(), state.retryCount(), state.status(),
                state.nextRetryTime(), now, state.error());
            if (OutboxStatus.DEAD.getCode().equals(state.status())) {
                count("dead");
                return DeliveryOutcome.DEAD;
            }
            count("retry");
            return DeliveryOutcome.RETRY;
        }
    }

    private void count(String result) {
        if (meterRegistry == null) {
            return;
        }
        Counter.builder("risk_outbox_dispatch_total")
            .tag("result", result)
            .register(meterRegistry)
            .increment();
    }

    private FailureState failureState(RiskOutboxEvent event, LocalDateTime now, RuntimeException exception) {
        int retryCount = (event.getRetryCount() == null ? 0 : event.getRetryCount()) + 1;
        int maxRetry = event.getMaxRetryCount() == null ? DEFAULT_MAX_RETRY : event.getMaxRetryCount();
        String message = StringUtils.substring(StringUtils.isBlank(exception.getMessage())
            ? exception.getClass().getSimpleName() : exception.getMessage(), 0, 1000);
        if (retryCount >= maxRetry) {
            return new FailureState(OutboxStatus.DEAD.getCode(), retryCount, null, message);
        }
        long delay = Math.min(MAX_BACKOFF_SECONDS, BASE_BACKOFF_SECONDS * (1L << Math.min(retryCount - 1, 10)));
        return new FailureState(OutboxStatus.FAIL.getCode(), retryCount, now.plusSeconds(delay), message);
    }

    private record FailureState(String status, int retryCount, LocalDateTime nextRetryTime, String error) {
    }

    private enum DeliveryOutcome {
        DELIVERED, RETRY, DEAD, SKIPPED
    }

    /** 单批投递结果，便于监控与任务回执。 */
    public record OutboxDispatchResult(int delivered, int failed, int dead, int recovered) {
    }
}
