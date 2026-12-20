package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.core.decision.DecisionChainExecutor;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.support.DecisionTestFixture;
import com.folypay.risk.support.InMemoryRiskDecisionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
}
