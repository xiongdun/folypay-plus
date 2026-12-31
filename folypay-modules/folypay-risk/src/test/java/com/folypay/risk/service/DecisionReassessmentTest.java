package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.core.decision.DecisionLineageResolver;
import com.folypay.risk.core.decision.DecisionResponseMapper;
import com.folypay.risk.core.decision.RiskDecisionOutboxFactory;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import com.folypay.risk.mapper.RiskReviewActionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import com.folypay.risk.service.impl.RiskReviewTransactionService;
import com.folypay.risk.support.DecisionTestFixture;
import com.folypay.risk.support.InMemoryRiskDecisionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("加验/补件/新版本关联重评与旧结论迟到隔离")
class DecisionReassessmentTest {

    @Test
    @DisplayName("新请求流水号创建关联原决策的新决策，重复触发幂等且原决策不可变")
    void shouldCreateLinkedNewDecisionAndKeepOriginalImmutable() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        DecisionApplicationService application = fixture.applicationService(fixture.realChain);
        DecisionLineageResolver lineage = new DecisionLineageResolver(store);
        ReflectionTestUtils.setField(application, "lineageResolver", lineage);
        DecisionReassessmentService service = new DecisionReassessmentService(application, store);

        RemoteRiskDecisionBo originalRequest = DecisionTestFixture.request("REQ-ORIGINAL");
        RemoteRiskDecisionVo original = application.evaluate(originalRequest);
        RiskDecision originalBefore = store.queryEntityById(original.getDecisionId());
        RemoteRiskDecisionBo first = nextRequest(originalRequest, "REQ-REASSESS-1");

        RemoteRiskDecisionVo reassessed = service.reassess(original.getDecisionId(), first, "STEP_UP");
        RemoteRiskDecisionVo duplicated = service.reassess(original.getDecisionId(), first, "STEP_UP");
        RiskDecision originalAfter = store.queryEntityById(original.getDecisionId());

        assertAll(
            () -> assertEquals("SUCCESS", reassessed.getProcessStatus()),
            () -> assertEquals("PASS", reassessed.getRiskResult()),
            () -> assertEquals(original.getDecisionId(), reassessed.getOriginalDecisionId()),
            () -> assertNotEquals(original.getDecisionId(), reassessed.getDecisionId()),
            () -> assertNotEquals(original.getRequestId(), first.getRequestId()),
            () -> assertEquals(reassessed.getDecisionId(), duplicated.getDecisionId()),
            () -> assertEquals(2, store.decisionCount()),
            () -> assertEquals(reassessed.getDecisionId(), lineage.currentEffective(original.getDecisionId()).getDecisionId()),
            () -> assertTrue(lineage.isSuperseded(original.getDecisionId())),
            () -> assertEquals(originalBefore.getRiskResult(), originalAfter.getRiskResult()),
            () -> assertEquals(originalBefore.getFinalFlag(), originalAfter.getFinalFlag()),
            () -> assertEquals(originalBefore.getRequestHash(), originalAfter.getRequestHash())
        );

        RemoteRiskDecisionVo oldView = application.getDecision(originalRequest.getSceneCode(), originalRequest.getRequestId());
        assertEquals(true, oldView.getExtensions().get("superseded"));
        assertEquals(reassessed.getDecisionId(), oldView.getExtensions().get("currentEffectiveDecisionId"));
    }

    @Test
    @DisplayName("多次重评保留完整链路，仅最新有效版本推进业务")
    void shouldKeepMultipleReassessEvidenceAndResolveCurrentEffective() {
        InMemoryRiskDecisionService store = new InMemoryRiskDecisionService();
        DecisionTestFixture fixture = new DecisionTestFixture(store);
        DecisionApplicationService application = fixture.applicationService(fixture.realChain);
        DecisionLineageResolver lineage = new DecisionLineageResolver(store);
        ReflectionTestUtils.setField(application, "lineageResolver", lineage);
        DecisionReassessmentService service = new DecisionReassessmentService(application, store);

        RemoteRiskDecisionBo originalRequest = DecisionTestFixture.request("REQ-MULTI-1");
        RemoteRiskDecisionVo original = application.evaluate(originalRequest);
        RemoteRiskDecisionVo second = service.reassess(original.getDecisionId(),
            nextRequest(originalRequest, "REQ-MULTI-2"), "STEP_UP");
        RemoteRiskDecisionVo third = service.reassess(second.getDecisionId(),
            nextRequest(originalRequest, "REQ-MULTI-3"), "NEW_VERSION");

        RiskDecision current = lineage.currentEffective(original.getDecisionId());
        RemoteRiskDecisionVo secondView = application.getDecision("CREDIT", "REQ-MULTI-2");
        assertAll(
            () -> assertEquals(3, store.decisionCount()),
            () -> assertEquals(second.getDecisionId(), third.getOriginalDecisionId()),
            () -> assertEquals(third.getDecisionId(), current.getDecisionId()),
            () -> assertEquals(third.getDecisionId(), lineage.currentEffective(second.getDecisionId()).getDecisionId()),
            () -> assertEquals(third.getDecisionId(), lineage.currentEffective(third.getDecisionId()).getDecisionId()),
            () -> assertEquals(true, secondView.getExtensions().get("superseded")),
            () -> assertEquals(third.getDecisionId(), secondView.getExtensions().get("currentEffectiveDecisionId")),
            () -> assertEquals("REQ-MULTI-1", store.queryEntityById(original.getDecisionId()).getRequestId()),
            () -> assertEquals("REQ-MULTI-2", store.queryEntityById(second.getDecisionId()).getRequestId()),
            () -> assertEquals("REQ-MULTI-3", store.queryEntityById(third.getDecisionId()).getRequestId())
        );
    }

    @Test
    @DisplayName("重评期间旧决策人工结论迟到被忽略且原决策不被覆盖")
    void shouldIgnoreLateReviewConclusionOfSupersededDecision() {
        IRiskDecisionService decisionService = mock(IRiskDecisionService.class);
        IRiskReviewTaskService taskService = mock(IRiskReviewTaskService.class);
        RiskReviewTaskMapper taskMapper = mock(RiskReviewTaskMapper.class);
        RiskReviewActionMapper actionMapper = mock(RiskReviewActionMapper.class);
        RiskOutboxEventMapper outboxMapper = mock(RiskOutboxEventMapper.class);
        RiskOutboxDispatchService outboxDispatchService = mock(RiskOutboxDispatchService.class);
        JsonMapper jsonMapper = JsonMapper.builder().build();
        RiskReviewTransactionService transaction = new RiskReviewTransactionService(decisionService, taskService,
            taskMapper, actionMapper, outboxMapper, new RiskDecisionOutboxFactory(jsonMapper,
            new DecisionResponseMapper(jsonMapper)), jsonMapper, outboxDispatchService);
        ReflectionTestUtils.setField(transaction, "lineageResolver", new DecisionLineageResolver(decisionService));

        RiskDecision old = new RiskDecision();
        old.setDecisionId(100L);
        old.setAttemptNo(1);
        old.setProcessStatus("SUCCESS");
        old.setRiskResult("MANUAL");
        old.setFinalFlag("N");
        RiskReviewTask task = new RiskReviewTask();
        task.setReviewTaskId(55L);
        task.setDecisionId(100L);
        task.setTaskStatus("IN_REVIEW");
        RiskDecision newer = new RiskDecision();
        newer.setDecisionId(200L);
        newer.setOriginalDecisionId(100L);
        when(taskService.queryEntityById(55L)).thenReturn(task);
        when(decisionService.queryEntityById(100L)).thenReturn(old);
        when(decisionService.queryLatestByOriginalDecisionId(100L)).thenReturn(newer);
        when(decisionService.queryLatestByOriginalDecisionId(200L)).thenReturn(null);

        ServiceException exception = assertThrows(ServiceException.class, () -> transaction.complete(100L, 55L,
            "PASS", "LATE_RESULT", "late review", 7L, "reviewer", false));

        assertAll(
            () -> assertTrue(exception.getMessage().contains("迟到结论")),
            () -> assertEquals("MANUAL", old.getRiskResult()),
            () -> verify(decisionService, never()).completeAttempt(any(RiskDecision.class)),
            () -> verify(outboxMapper, never()).insert(any(RiskOutboxEvent.class))
        );
    }

    private RemoteRiskDecisionBo nextRequest(RemoteRiskDecisionBo original, String requestId) {
        RemoteRiskDecisionBo request = DecisionTestFixture.request(requestId);
        request.setSceneCode(original.getSceneCode());
        request.setBizType(original.getBizType());
        request.setBizId(original.getBizId());
        request.setBizNo(original.getBizNo());
        request.setCustomerId(original.getCustomerId());
        request.setProductId(original.getProductId());
        request.setContextSnapshot(new java.util.LinkedHashMap<>(original.getContextSnapshot()));
        return request;
    }
}
