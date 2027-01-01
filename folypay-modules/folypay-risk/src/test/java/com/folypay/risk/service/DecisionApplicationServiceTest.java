package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.core.decision.DecisionChainExecutor;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.core.evidence.StoredEvidencePayload;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.mapper.RiskDecisionPayloadMapper;
import com.folypay.risk.support.DecisionTestFixture;
import com.folypay.risk.support.InMemoryRiskDecisionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 业务幂等、并发唯一性及失败恢复的离线应用服务测试。
 */
@DisplayName("风险决策应用服务")
class DecisionApplicationServiceTest {

    @Test
    @DisplayName("关闭FRAUD在线开关后拒绝新FRAUD受理与执行，历史查询与其他场景保持可用")
    void shouldRejectNewFraudOnlineDecisionsWhenSwitchDisabledButKeepHistoryReadable() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        DecisionApplicationService application = fixture.applicationService(fixture.realChain);
        RemoteRiskDecisionBo historicalFraud = DecisionTestFixture.request("REQ-FRAUD-HIST");
        historicalFraud.setSceneCode("FRAUD");
        historicalFraud.setDecisionDomain("FRAUD");
        RemoteRiskDecisionVo historical = application.evaluate(historicalFraud);

        ReflectionTestUtils.setField(fixture.validator, "fraudSceneOnlineEnabled", false);
        ReflectionTestUtils.setField(application, "fraudSceneOnlineEnabled", false);
        RemoteRiskDecisionBo newFraud = DecisionTestFixture.request("REQ-FRAUD-NEW");
        newFraud.setSceneCode("FRAUD");
        newFraud.setDecisionDomain("FRAUD");

        ServiceException acceptError = org.junit.jupiter.api.Assertions.assertThrows(ServiceException.class,
            () -> application.accept(newFraud));
        ServiceException evaluateError = org.junit.jupiter.api.Assertions.assertThrows(ServiceException.class,
            () -> application.evaluate(newFraud));
        RemoteRiskDecisionVo recoveredHistory = application.getDecision("FRAUD", "REQ-FRAUD-HIST");
        RemoteRiskDecisionVo credit = application.evaluate(DecisionTestFixture.request("REQ-CREDIT-AFTER-DISABLE"));

        assertAll(
            () -> assertEquals("PASS", historical.getRiskResult()),
            () -> assertTrue(acceptError.getMessage().contains("FRAUD")),
            () -> assertTrue(evaluateError.getMessage().contains("FRAUD")),
            () -> assertNotNull(recoveredHistory),
            () -> assertEquals(historical.getDecisionId(), recoveredHistory.getDecisionId()),
            () -> assertEquals("PASS", recoveredHistory.getRiskResult()),
            () -> assertNotNull(credit),
            () -> assertEquals("PASS", credit.getRiskResult()),
            () -> assertFalse(store.decisionCount() < 2)
        );
    }

    @Test
    @DisplayName("并发提交仅创建一个决策主体并写入一次最终结论")
    void shouldCreateOnlyOneDecisionAndOneFinalResultUnderConcurrency() throws Exception {
        int concurrency = 8;
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService(concurrency);
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        CountDownLatch callersReady = new CountDownLatch(concurrency);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch chainEntered = new CountDownLatch(1);
        CountDownLatch releaseChain = new CountDownLatch(1);
        DecisionChainExecutor blockingChain = context -> {
            chainEntered.countDown();
            try {
                if (!releaseChain.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("测试链释放超时");
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(exception);
            }
            fixture.realChain.execute(context);
        };
        DecisionApplicationService application = fixture.applicationService(blockingChain);
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-CONCURRENT");
        ExecutorService executor = Executors.newFixedThreadPool(concurrency);
        try {
            List<Future<RemoteRiskDecisionVo>> futures = new ArrayList<>();
            for (int index = 0; index < concurrency; index++) {
                futures.add(executor.submit(() -> {
                    callersReady.countDown();
                    assertTrue(start.await(10, TimeUnit.SECONDS));
                    return application.evaluate(request);
                }));
            }
            assertTrue(callersReady.await(10, TimeUnit.SECONDS));
            start.countDown();
            assertTrue(chainEntered.await(10, TimeUnit.SECONDS));
            assertTrue(store.awaitStartAttempts());
            releaseChain.countDown();
            List<RemoteRiskDecisionVo> responses = new ArrayList<>();
            for (Future<RemoteRiskDecisionVo> future : futures) {
                responses.add(future.get(10, TimeUnit.SECONDS));
            }

            assertAll(
                () -> assertEquals(1, store.decisionCount()),
                () -> assertEquals(1, store.finalDecisionCount()),
                () -> assertEquals(1, store.finalWrites()),
                () -> assertEquals(1, store.successfulStarts()),
                () -> assertTrue(store.insertAttempts() >= 1),
                () -> assertTrue(responses.stream().allMatch(item -> item.getDecisionId() != null)),
                () -> assertEquals(1, responses.stream().map(RemoteRiskDecisionVo::getDecisionId).distinct().count())
            );
            RemoteRiskDecisionVo recovered = application.getDecision("CREDIT", "REQ-CONCURRENT");
            assertEquals("PASS", recovered.getRiskResult());
            assertTrue(recovered.getFinalFlag());
            assertEquals(1, recovered.getExtensions().get("attemptNo"));
        } finally {
            releaseChain.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    @Test
    @DisplayName("技术失败不伪造拒绝，重试递增尝试号并恢复同一最终结果")
    void shouldRecoverFailedAttemptWithSameBusinessKey() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        CountDownLatch firstCall = new CountDownLatch(1);
        DecisionChainExecutor recoverableChain = context -> {
            if (firstCall.getCount() > 0) {
                firstCall.countDown();
                throw new IllegalStateException("simulated technical failure");
            }
            fixture.realChain.execute(context);
        };
        DecisionApplicationService application = fixture.applicationService(recoverableChain);
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-RECOVERY");

        RemoteRiskDecisionVo failed = application.evaluate(request);
        RemoteRiskDecisionVo failedSnapshot = application.getDecision("CREDIT", "REQ-RECOVERY");
        RemoteRiskDecisionVo recovered = application.evaluate(request);
        RemoteRiskDecisionVo repeated = application.evaluate(request);

        assertAll(
            () -> assertEquals(ProcessStatus.FAIL.getCode(), failed.getProcessStatus()),
            () -> assertNull(failed.getRiskResult()),
            () -> assertFalse(failed.getFinalFlag()),
            () -> assertEquals("DECISION_EXECUTION_ERROR", failed.getExtensions().get("errorCode")),
            () -> assertEquals(failed.getDecisionId(), failedSnapshot.getDecisionId()),
            () -> assertEquals(1, failed.getExtensions().get("attemptNo")),
            () -> assertEquals(failed.getDecisionId(), recovered.getDecisionId()),
            () -> assertEquals("PASS", recovered.getRiskResult()),
            () -> assertTrue(recovered.getFinalFlag()),
            () -> assertEquals(2, recovered.getExtensions().get("attemptNo")),
            () -> assertEquals(recovered.getRiskResult(), repeated.getRiskResult()),
            () -> assertEquals(2, repeated.getExtensions().get("attemptNo")),
            () -> assertEquals(1, store.decisionCount()),
            () -> assertEquals(1, store.finalDecisionCount()),
            () -> assertEquals(1, store.finalWrites())
        );
    }

    @Test
    @DisplayName("同一报文的 Map 插入顺序不影响幂等请求摘要")
    void shouldCanonicalizeRequestFingerprint() {
        DecisionTestFixture fixture = new DecisionTestFixture(new InMemoryRiskDecisionService());
        RemoteRiskDecisionBo first = DecisionTestFixture.request("REQ-HASH");
        RemoteRiskDecisionBo second = DecisionTestFixture.request("REQ-HASH");
        LinkedHashMap<String, Object> reversed = new LinkedHashMap<>();
        List<Map.Entry<String, Object>> entries = new ArrayList<>(second.getContextSnapshot().entrySet());
        for (int index = entries.size() - 1; index >= 0; index--) {
            Map.Entry<String, Object> entry = entries.get(index);
            reversed.put(entry.getKey(), entry.getValue());
        }
        second.setContextSnapshot(reversed);

        assertEquals(fixture.fingerprint.calculate(first), fixture.fingerprint.calculate(second));
    }

    @Test
    @DisplayName("证据业务写入失败返回可恢复 FAIL 而不是最终通过")
    void shouldReturnRetryableFailureWhenEvidencePersistenceRejectsWrite() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store, context -> {
            throw new ServiceException("injected evidence write rejection");
        });
        DecisionApplicationService application = fixture.applicationService(fixture.realChain);

        RemoteRiskDecisionVo response = application.evaluate(DecisionTestFixture.request("REQ-EVIDENCE-FAIL"));

        assertAll(
            () -> assertEquals(ProcessStatus.FAIL.getCode(), response.getProcessStatus()),
            () -> assertNull(response.getRiskResult()),
            () -> assertFalse(response.getFinalFlag()),
            () -> assertEquals("DECISION_EVIDENCE_ERROR", response.getExtensions().get("errorCode")),
            () -> assertEquals(0, store.finalDecisionCount()),
            () -> assertEquals(0, store.finalWrites())
        );
    }

    @Test
    @DisplayName("调用超时映射为可恢复 FAIL，可通过原业务键查询")
    void shouldMapTimeoutToRetryableFailure() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        DecisionApplicationService application = fixture.applicationService(context -> {
            throw new IllegalStateException(new TimeoutException("provider timeout"));
        });

        RemoteRiskDecisionVo response = application.evaluate(DecisionTestFixture.request("REQ-TIMEOUT"));
        RemoteRiskDecisionVo recovered = application.getDecision("CREDIT", "REQ-TIMEOUT");

        assertAll(
            () -> assertEquals("FAIL", response.getProcessStatus()),
            () -> assertNull(response.getRiskResult()),
            () -> assertFalse(response.getFinalFlag()),
            () -> assertEquals("DECISION_TIMEOUT", response.getExtensions().get("errorCode")),
            () -> assertEquals(response.getDecisionId(), recovered.getDecisionId()),
            () -> assertEquals(1, store.decisionCount()),
            () -> assertEquals(0, store.finalDecisionCount())
        );
    }

    @Test
    @DisplayName("结果查询装配补件只读投影且不增加决策写入")
    void shouldAttachReadOnlySupplementProjectionOnGetDecision() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        DecisionApplicationService application = fixture.applicationService(fixture.realChain);
        RiskSupplementProjectionService projection = org.mockito.Mockito.mock(RiskSupplementProjectionService.class);
        org.springframework.test.util.ReflectionTestUtils.setField(application, "supplementProjectionService", projection);
        org.mockito.Mockito.doAnswer(invocation -> {
            RemoteRiskDecisionVo response = invocation.getArgument(0);
            response.setSupplementItems(List.of("INCOME"));
            response.setDueTime(java.time.LocalDateTime.of(2026, 12, 20, 12, 0));
            response.setReviewStatus("WAITING_SUPPLEMENT");
            return null;
        }).when(projection).fill(org.mockito.ArgumentMatchers.any());
        application.evaluate(DecisionTestFixture.request("REQ-SUPPLEMENT-PROJECTION"));

        RemoteRiskDecisionVo response = application.getDecision("CREDIT", "REQ-SUPPLEMENT-PROJECTION");

        assertEquals(List.of("INCOME"), response.getSupplementItems());
        assertEquals("WAITING_SUPPLEMENT", response.getReviewStatus());
        org.mockito.Mockito.verify(projection).fill(org.mockito.ArgumentMatchers.any());
        assertEquals(1, store.decisionCount());
        assertEquals(1, store.finalWrites());
    }

    @Test
    @DisplayName("异步受理立即返回处理中，后台执行完成后可查询最终结果")
    void shouldAcceptAsyncImmediatelyAndCompleteInBackground() throws Exception {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService(4);
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        DecisionChainExecutor blockingChain = context -> {
            entered.countDown();
            try {
                if (!release.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("测试链释放超时");
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(exception);
            }
            fixture.realChain.execute(context);
        };
        DecisionApplicationService application = fixture.applicationService(blockingChain);
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-ASYNC-ACCEPT");
        try {
            RemoteRiskDecisionVo accepted = application.accept(request);
            assertAll(
                () -> assertNotNull(accepted.getDecisionId()),
                () -> assertFalse(Boolean.TRUE.equals(accepted.getFinalFlag())),
                () -> assertEquals(ProcessStatus.PENDING.getCode(), accepted.getProcessStatus())
            );
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            release.countDown();

            RemoteRiskDecisionVo completed = null;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (System.nanoTime() < deadline) {
                RemoteRiskDecisionVo current = application.getDecision("CREDIT", "REQ-ASYNC-ACCEPT");
                if (current != null && Boolean.TRUE.equals(current.getFinalFlag())) {
                    completed = current;
                    break;
                }
                Thread.sleep(20L);
            }
            assertNotNull(completed);
            RemoteRiskDecisionVo finalResult = completed;
            assertAll(
                () -> assertEquals("PASS", finalResult.getRiskResult()),
                () -> assertEquals(1, store.decisionCount()),
                () -> assertEquals(1, store.finalWrites())
            );
        } finally {
            release.countDown();
        }
    }

    @Test
    @DisplayName("异步执行技术失败写入失败事件且保持可恢复FAIL")
    void shouldPublishFailureEventWhenAsyncExecutionFails() throws Exception {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        DecisionApplicationService application = fixture.applicationService(context -> {
            throw new IllegalStateException("model unavailable");
        });
        com.folypay.risk.mapper.RiskOutboxEventMapper outboxMapper =
            org.mockito.Mockito.mock(com.folypay.risk.mapper.RiskOutboxEventMapper.class);
        com.folypay.risk.core.decision.RiskDecisionOutboxFactory outboxFactory =
            new com.folypay.risk.core.decision.RiskDecisionOutboxFactory(fixture.jsonMapper, fixture.responseMapper);
        RiskOutboxDispatchService outboxDispatchService = Mockito.mock(RiskOutboxDispatchService.class);
        Mockito.when(outboxMapper.insert(org.mockito.ArgumentMatchers.any(com.folypay.risk.domain.RiskOutboxEvent.class)))
            .thenAnswer(invocation -> {
                com.folypay.risk.domain.RiskOutboxEvent event = invocation.getArgument(0);
                event.setOutboxId(9555L);
                return 1;
            });
        org.springframework.test.util.ReflectionTestUtils.setField(application, "outboxEventMapper", outboxMapper);
        org.springframework.test.util.ReflectionTestUtils.setField(application, "outboxFactory", outboxFactory);
        org.springframework.test.util.ReflectionTestUtils.setField(application, "outboxDispatchService",
            outboxDispatchService);
        org.mockito.ArgumentCaptor<com.folypay.risk.domain.RiskOutboxEvent> captor =
            org.mockito.ArgumentCaptor.forClass(com.folypay.risk.domain.RiskOutboxEvent.class);

        application.accept(DecisionTestFixture.request("REQ-ASYNC-FAIL"));
        org.mockito.Mockito.verify(outboxMapper, org.mockito.Mockito.timeout(5000)).insert(captor.capture());
        Mockito.verify(outboxDispatchService, Mockito.timeout(5000)).dispatchAfterCommit(9555L);
        com.folypay.risk.domain.RiskOutboxEvent failureEvent = captor.getValue();
        assertAll(
            () -> assertEquals("DECISION_FAILED", failureEvent.getEventType()),
            () -> assertTrue(failureEvent.getEventId().startsWith("DECISION_FAILED-")),
            () -> assertTrue(failureEvent.getPayloadData().contains("DECISION_EXECUTION_ERROR")),
            () -> assertEquals(0, store.finalWrites())
        );

        RemoteRiskDecisionVo recovered = null;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            RemoteRiskDecisionVo current = application.getDecision("CREDIT", "REQ-ASYNC-FAIL");
            if (current != null && ProcessStatus.FAIL.getCode().equals(current.getProcessStatus())) {
                recovered = current;
                break;
            }
            Thread.sleep(20L);
        }
        assertNotNull(recovered);
        assertEquals(ProcessStatus.FAIL.getCode(), recovered.getProcessStatus());
    }

    @Test
    @DisplayName("恢复任务按受理快照重新执行待处理决策且不新建决策主体")
    void shouldRecoverPendingDecisionFromAcceptedSnapshot() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        DecisionApplicationService application = fixture.applicationService(fixture.realChain);
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-RECOVER-PENDING");
        RiskDecision pending = new RiskDecision();
        pending.setSceneCode(request.getSceneCode());
        pending.setRequestId(request.getRequestId());
        pending.setRequestHash(fixture.fingerprint.calculate(request));
        pending.setProcessStatus(ProcessStatus.PENDING.getCode());
        pending.setFinalFlag("N");
        pending.setAttemptNo(0);
        store.insertDecision(pending);
        com.folypay.risk.mapper.RiskDecisionMapper decisionMapper =
            org.mockito.Mockito.mock(com.folypay.risk.mapper.RiskDecisionMapper.class);
        com.folypay.risk.mapper.RiskDecisionPayloadMapper payloadMapper =
            org.mockito.Mockito.mock(com.folypay.risk.mapper.RiskDecisionPayloadMapper.class);
        com.folypay.risk.core.evidence.EvidencePayloadStorage payloadStorage =
            org.mockito.Mockito.mock(com.folypay.risk.core.evidence.EvidencePayloadStorage.class);
        com.folypay.risk.domain.RiskDecisionPayload row = new com.folypay.risk.domain.RiskDecisionPayload();
        row.setStorageType("OSS");
        row.setPayloadUri("oss://risk/payload/1");
        row.setPayloadSummary("summary");
        row.setPayloadHash("hash");
        org.mockito.Mockito.when(decisionMapper.selectRecoverable(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt()))
            .thenReturn(List.of(store.queryEntityById(pending.getDecisionId())));
        org.mockito.Mockito.when(payloadMapper.selectOne(org.mockito.ArgumentMatchers.any())).thenReturn(row);
        org.mockito.Mockito.when(payloadStorage.load(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
            .thenReturn(fixture.jsonMapper.writeValueAsString(request));
        org.springframework.test.util.ReflectionTestUtils.setField(application, "decisionMapper", decisionMapper);
        org.springframework.test.util.ReflectionTestUtils.setField(application, "decisionPayloadMapper", payloadMapper);
        org.springframework.test.util.ReflectionTestUtils.setField(application, "evidencePayloadStorage", payloadStorage);
        org.springframework.test.util.ReflectionTestUtils.setField(application, "configuredJsonMapper", fixture.jsonMapper);

        int recovered = application.recoverPending(10);

        RemoteRiskDecisionVo result = application.getDecision("CREDIT", "REQ-RECOVER-PENDING");
        assertAll(
            () -> assertEquals(1, recovered),
            () -> assertEquals(1, store.decisionCount()),
            () -> assertEquals(1, store.finalWrites()),
            () -> assertEquals("PASS", result.getRiskResult()),
            () -> assertTrue(result.getFinalFlag())
        );
    }

    @Test
    @DisplayName("活跃处理中请求直接返回进度，超时处理中主体允许原键恢复")
    void shouldReturnActiveProgressAndRecoverStaleProcessing() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        DecisionApplicationService application = fixture.applicationService(fixture.realChain);
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-PROCESSING");
        RiskDecision processing = new RiskDecision();
        processing.setSceneCode(request.getSceneCode());
        processing.setRequestId(request.getRequestId());
        processing.setRequestHash(fixture.fingerprint.calculate(request));
        processing.setProcessStatus(ProcessStatus.PROCESSING.getCode());
        processing.setFinalFlag("N");
        processing.setAttemptNo(3);
        processing.setStartTime(java.time.LocalDateTime.now());
        store.insertDecision(processing);

        RemoteRiskDecisionVo active = application.evaluate(request);
        assertAll(
            () -> assertEquals(ProcessStatus.PROCESSING.getCode(), active.getProcessStatus()),
            () -> assertEquals(3, active.getExtensions().get("attemptNo")),
            () -> assertEquals(0, store.successfulStarts()),
            () -> assertEquals(1, store.decisionCount())
        );

        RiskDecision stale = store.queryByRequest("CREDIT", "REQ-PROCESSING");
        stale.setStartTime(java.time.LocalDateTime.now().minusMinutes(10));
        store.replaceForTest(stale);
        RemoteRiskDecisionVo recovered = application.evaluate(request);
        assertAll(
            () -> assertTrue(recovered.getFinalFlag()),
            () -> assertEquals("PASS", recovered.getRiskResult()),
            () -> assertEquals(4, recovered.getExtensions().get("attemptNo")),
            () -> assertEquals(1, store.decisionCount()),
            () -> assertNotNull(application.getDecision("CREDIT", "REQ-PROCESSING"))
        );
    }

    @Test
    @DisplayName("新请求异步受理直接写入决策与请求快照且不执行冗余预查")
    void shouldPersistNewAcceptedRequestWithoutPreselect() throws Exception {
        InMemoryRiskDecisionService store = Mockito.spy(new InMemoryRiskDecisionService());
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        DecisionApplicationService application = fixture.applicationService(context -> {
            entered.countDown();
            try {
                release.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            fixture.realChain.execute(context);
        });
        RiskDecisionPayloadMapper payloadMapper = Mockito.mock(RiskDecisionPayloadMapper.class);
        EvidencePayloadStorage payloadStorage = Mockito.mock(EvidencePayloadStorage.class);
        Mockito.when(payloadStorage.store(Mockito.anyLong(), Mockito.eq(0), Mockito.eq("REQUEST_INPUT"),
                Mockito.anyString()))
            .thenReturn(new StoredEvidencePayload("DB", "", "hash", "N", "{}"));
        Mockito.when(payloadMapper.insert(Mockito.any(RiskDecisionPayload.class))).thenReturn(1);
        ReflectionTestUtils.setField(application, "decisionPayloadMapper", payloadMapper);
        ReflectionTestUtils.setField(application, "evidencePayloadStorage", payloadStorage);
        ReflectionTestUtils.setField(application, "configuredJsonMapper", fixture.jsonMapper);
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-ACCEPT-NEW");
        try {
            RemoteRiskDecisionVo accepted = application.accept(request);
            ArgumentCaptor<RiskDecisionPayload> captor = ArgumentCaptor.forClass(RiskDecisionPayload.class);
            Mockito.verify(payloadMapper).insert(captor.capture());
            RiskDecisionPayload saved = captor.getValue();
            assertAll(
                () -> assertNotNull(accepted.getDecisionId()),
                () -> assertEquals(ProcessStatus.PENDING.getCode(), accepted.getProcessStatus()),
                () -> assertEquals(1, store.decisionCount()),
                () -> assertEquals(accepted.getDecisionId(), saved.getDecisionId()),
                () -> assertEquals("REQUEST_INPUT", saved.getPayloadType()),
                () -> assertEquals(0, saved.getAttemptNo()),
                () -> assertEquals("DB", saved.getStorageType()),
                () -> assertEquals("hash", saved.getPayloadHash())
            );
            Mockito.verify(store, Mockito.never()).queryByRequest("CREDIT", "REQ-ACCEPT-NEW");
            Mockito.verify(payloadMapper, Mockito.never()).selectOne(Mockito.any());
            Mockito.verify(payloadStorage).store(Mockito.eq(accepted.getDecisionId()), Mockito.eq(0),
                Mockito.eq("REQUEST_INPUT"), Mockito.anyString());
        } finally {
            release.countDown();
        }
    }

    @Test
    @DisplayName("重复受理复用已有决策并仅在请求快照缺失时补写")
    void shouldReuseExistingDecisionAndBackfillMissingSnapshot() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-ACCEPT-DUPLICATE");
        RiskDecision pending = new RiskDecision();
        pending.setSceneCode(request.getSceneCode());
        pending.setRequestId(request.getRequestId());
        pending.setRequestHash(fixture.fingerprint.calculate(request));
        pending.setProcessStatus(ProcessStatus.PENDING.getCode());
        pending.setRiskResult("");
        pending.setFinalFlag("N");
        pending.setAttemptNo(0);
        store.insertDecision(pending);
        DecisionApplicationService application = fixture.applicationService(fixture.realChain);
        RiskDecisionPayloadMapper payloadMapper = Mockito.mock(RiskDecisionPayloadMapper.class);
        EvidencePayloadStorage payloadStorage = Mockito.mock(EvidencePayloadStorage.class);
        Mockito.when(payloadMapper.selectOne(Mockito.any())).thenReturn(null);
        Mockito.when(payloadStorage.store(Mockito.anyLong(), Mockito.eq(0), Mockito.eq("REQUEST_INPUT"),
                Mockito.anyString()))
            .thenReturn(new StoredEvidencePayload("DB", "", "hash", "N", "{}"));
        Mockito.when(payloadMapper.insert(Mockito.any(RiskDecisionPayload.class))).thenReturn(1);
        ReflectionTestUtils.setField(application, "decisionPayloadMapper", payloadMapper);
        ReflectionTestUtils.setField(application, "evidencePayloadStorage", payloadStorage);
        ReflectionTestUtils.setField(application, "configuredJsonMapper", fixture.jsonMapper);

        RemoteRiskDecisionVo accepted = application.accept(request);

        ArgumentCaptor<RiskDecisionPayload> captor = ArgumentCaptor.forClass(RiskDecisionPayload.class);
        Mockito.verify(payloadMapper).insert(captor.capture());
        assertAll(
            () -> assertEquals(pending.getDecisionId(), accepted.getDecisionId()),
            () -> assertEquals(1, store.decisionCount()),
            () -> assertEquals(2, store.insertAttempts()),
            () -> assertEquals(pending.getDecisionId(), captor.getValue().getDecisionId())
        );
        Mockito.verify(payloadMapper).selectOne(Mockito.any());
        Mockito.verify(payloadStorage).store(Mockito.eq(pending.getDecisionId()), Mockito.eq(0),
            Mockito.eq("REQUEST_INPUT"), Mockito.anyString());
    }

    @Test
    @DisplayName("已有请求快照时不重复写入受理证据")
    void shouldNotRewriteExistingAcceptedRequestSnapshot() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-ACCEPT-SNAPSHOT-EXISTS");
        RiskDecision pending = new RiskDecision();
        pending.setSceneCode(request.getSceneCode());
        pending.setRequestId(request.getRequestId());
        pending.setRequestHash(fixture.fingerprint.calculate(request));
        pending.setProcessStatus(ProcessStatus.PENDING.getCode());
        pending.setRiskResult("");
        pending.setFinalFlag("N");
        pending.setAttemptNo(0);
        store.insertDecision(pending);
        DecisionApplicationService application = fixture.applicationService(fixture.realChain);
        RiskDecisionPayloadMapper payloadMapper = Mockito.mock(RiskDecisionPayloadMapper.class);
        EvidencePayloadStorage payloadStorage = Mockito.mock(EvidencePayloadStorage.class);
        Mockito.when(payloadMapper.selectOne(Mockito.any())).thenReturn(new RiskDecisionPayload());
        ReflectionTestUtils.setField(application, "decisionPayloadMapper", payloadMapper);
        ReflectionTestUtils.setField(application, "evidencePayloadStorage", payloadStorage);
        ReflectionTestUtils.setField(application, "configuredJsonMapper", fixture.jsonMapper);

        RemoteRiskDecisionVo accepted = application.accept(request);

        assertAll(
            () -> assertEquals(pending.getDecisionId(), accepted.getDecisionId()),
            () -> assertEquals(1, store.decisionCount())
        );
        Mockito.verify(payloadMapper).selectOne(Mockito.any());
        Mockito.verify(payloadMapper, Mockito.never()).insert(Mockito.any(RiskDecisionPayload.class));
        Mockito.verify(payloadStorage, Mockito.never()).store(Mockito.anyLong(), Mockito.anyInt(),
            Mockito.anyString(), Mockito.anyString());
    }
}
