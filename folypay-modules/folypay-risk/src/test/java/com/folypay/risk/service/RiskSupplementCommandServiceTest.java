package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementEvidence;
import com.folypay.risk.api.domain.RemoteRiskSupplementResultVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementSubmitBo;
import com.folypay.risk.core.decision.DecisionRequestFingerprint;
import com.folypay.risk.core.decision.DecisionResponseMapper;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.mapper.RiskReviewActionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RiskSupplementCommandServiceTest {

    @Mock
    private IRiskDecisionService decisionService;
    @Mock
    private IRiskReviewService reviewService;
    @Mock
    private RiskReviewTaskMapper reviewTaskMapper;
    @Mock
    private RiskReviewActionMapper reviewActionMapper;
    @Mock
    private EvidencePayloadStorage payloadStorage;
    @Mock
    private DecisionResponseMapper responseMapper;

    private DecisionRequestFingerprint requestFingerprint;
    private RiskSupplementCommandService commandService;
    private RiskDecision original;
    private RiskReviewTask task;

    @BeforeEach
    void setUp() {
        JsonMapper jsonMapper = JsonMapper.builder().findAndAddModules().build();
        requestFingerprint = new DecisionRequestFingerprint(jsonMapper);
        commandService = new RiskSupplementCommandService(decisionService, reviewService, reviewTaskMapper,
            reviewActionMapper, payloadStorage, responseMapper, requestFingerprint, jsonMapper);
        original = new RiskDecision();
        original.setDecisionId(100L);
        original.setRequestId("CA100");
        original.setSceneCode("CREDIT");
        original.setBizType("CREDIT");
        original.setBizId(11L);
        original.setBizNo("CA100");
        original.setCustomerId(7L);
        original.setProductId(22L);
        original.setChannel("MALL_H5");
        original.setRiskResult("SUPPLEMENT");
        original.setFinalFlag("N");
        original.setSnapshotUri("oss://risk/snapshot");
        original.setSnapshotHash("hash");
        task = new RiskReviewTask();
        task.setReviewTaskId(55L);
        task.setDecisionId(100L);
        task.setTaskStatus("WAITING_SUPPLEMENT");
        task.setAssigneeId(8001L);
        task.setDueTime(LocalDateTime.now().plusHours(1));
        lenient().when(decisionService.queryEntityById(100L)).thenReturn(original);
        lenient().when(reviewTaskMapper.selectList(any())).thenReturn(List.of(task));
        lenient().when(payloadStorage.load("OSS", "oss://risk/snapshot", null, "hash"))
            .thenReturn("{\"monthlyIncome\":12000}");
    }

    @Test
    void submitUsesOriginalTaskSnapshotAndLinkedStableReassessment() {
        when(reviewActionMapper.selectList(any())).thenReturn(List.of(requestAction()));
        when(reviewService.reassess(eq(55L), any(), eq(8001L), eq("CUSTOMER_7")))
            .thenReturn(remoteDecision(200L, "SUCCESS", "PASS", true));
        RiskDecision linked = linkedDecision(200L);
        when(decisionService.queryEntityById(200L)).thenReturn(linked);

        RemoteRiskSupplementResultVo result = commandService.submit(bo());

        ArgumentCaptor<RemoteRiskDecisionBo> captor = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(reviewService).submitSupplement(eq(55L), eq(List.of("INCOME")), contains("customer-supplement:REQ-S1|"),
            eq("CUSTOMER_SUPPLEMENT"), eq(8001L), eq("CUSTOMER_7"));
        verify(reviewService).reassess(eq(55L), captor.capture(), eq(8001L), eq("CUSTOMER_7"));
        RemoteRiskDecisionBo reassessment = captor.getValue();
        assertNotEquals(original.getRequestId(), reassessment.getRequestId());
        assertTrue(reassessment.getRequestId().startsWith("SR-"));
        assertEquals(100L, linked.getOriginalDecisionId());
        assertEquals(11L, reassessment.getBizId());
        assertEquals(7L, reassessment.getCustomerId());
        assertEquals(0, new BigDecimal("12000").compareTo(
            (BigDecimal) reassessment.getContextSnapshot().get("monthlyIncome")));
        @SuppressWarnings("unchecked")
        Map<String, Object> supplement = (Map<String, Object>) reassessment.getContextSnapshot().get("supplement");
        assertEquals(List.of("INCOME"), supplement.get("itemCodes"));
        assertEquals("nueva direccion", ((Map<String, Object>) supplement.get("content")).get("addressNote"));
        assertEquals("PASS", result.getRiskResult());
        assertEquals(200L, result.getReassessmentDecisionId());
        assertFalse(result.getDuplicated());
    }

    @Test
    void duplicateRequestReturnsSameLinkedResultWithoutSecondSubmitOrReassessment() {
        RiskDecision linked = linkedDecision(200L);
        when(decisionService.queryByRequest(eq("CREDIT"), anyString())).thenReturn(linked);
        when(responseMapper.toRemote(linked)).thenReturn(remoteDecision(200L, "SUCCESS", "PASS", true));
        when(decisionService.queryEntityById(200L)).thenReturn(linked);

        RemoteRiskSupplementResultVo result = commandService.submit(bo());

        assertTrue(result.getDuplicated());
        assertEquals(200L, result.getReassessmentDecisionId());
        verify(reviewService, never()).submitSupplement(any(), any(), any(), any(), any(), any());
        verify(reviewService, never()).reassess(any(), any(), any(), any());
    }

    @Test
    void sameRequestIdWithDifferentContentIsRejected() {
        RiskDecision linked = linkedDecision(200L);
        linked.setRequestHash("first-hash");
        when(decisionService.queryByRequest(eq("CREDIT"), anyString())).thenReturn(linked);

        assertThrows(ServiceException.class, () -> commandService.submit(bo()));
        verify(reviewService, never()).submitSupplement(any(), any(), any(), any(), any(), any());
        verify(reviewService, never()).reassess(any(), any(), any(), any());
    }

    @Test
    void timeoutRetryRecoversExistingReassessmentWithoutSecondAttempt() {
        when(reviewActionMapper.selectList(any())).thenReturn(List.of(requestAction()));
        when(reviewService.reassess(any(), any(), any(), any())).thenThrow(new IllegalStateException("timeout"));
        assertThrows(IllegalStateException.class, () -> commandService.submit(bo()));

        RiskDecision linked = linkedDecision(200L);
        when(decisionService.queryByRequest(eq("CREDIT"), anyString())).thenReturn(linked);
        when(responseMapper.toRemote(linked)).thenReturn(remoteDecision(200L, "SUCCESS", "PASS", true));
        when(decisionService.queryEntityById(200L)).thenReturn(linked);
        RemoteRiskSupplementResultVo recovered = commandService.submit(bo());

        assertTrue(recovered.getDuplicated());
        verify(reviewService, times(1)).reassess(any(), any(), any(), any());
        verify(reviewService, times(1)).submitSupplement(any(), any(), any(), any(), any(), any());
    }

    @Test
    void getSupplementAfterSubmittedActionIsReadOnlyProcessing() {
        task.setTaskStatus("IN_REVIEW");
        RiskReviewAction submitted = requestAction();
        submitted.setActionType("SUBMIT_SUPPLEMENT");
        submitted.setSupplementUri("customer-supplement:REQ-S1|[]");
        when(reviewActionMapper.selectList(any())).thenReturn(List.of(submitted));
        when(decisionService.queryByRequest(eq("CREDIT"), anyString())).thenReturn(null);

        RemoteRiskSupplementResultVo result = commandService.get("CREDIT", 100L, 7L, "REQ-S1");

        assertEquals("PROCESSING", result.getProcessStatus());
        assertTrue(result.getDuplicated());
        verifyNoInteractions(reviewService);
    }

    @Test
    void unknownSupplementWithoutTaskReturnsNullWithoutSideEffects() {
        when(reviewTaskMapper.selectList(any())).thenReturn(List.of());

        assertNull(commandService.get("CREDIT", 100L, 7L, "UNKNOWN"));
        verifyNoInteractions(reviewService);
    }

    @Test
    void expiredOrCrossCustomerSubmissionIsRejectedBeforeTaskWrites() {
        task.setDueTime(LocalDateTime.now().minusMinutes(1));
        assertThrows(ServiceException.class, () -> commandService.submit(bo()));

        RemoteRiskSupplementSubmitBo otherCustomer = bo();
        otherCustomer.setCustomerId(8L);
        assertThrows(ServiceException.class, () -> commandService.submit(otherCustomer));
        verify(reviewService, never()).submitSupplement(any(), any(), any(), any(), any(), any());
        verify(reviewService, never()).reassess(any(), any(), any(), any());
    }

    @Test
    void itemOutsideOriginalRequestIsRejected() {
        when(reviewActionMapper.selectList(any())).thenReturn(List.of(requestAction()));
        RemoteRiskSupplementSubmitBo request = bo();
        request.setItemCodes(List.of("ADDRESS"));
        request.setEvidences(List.of());

        assertThrows(ServiceException.class, () -> commandService.submit(request));
        verify(reviewService, never()).reassess(any(), any(), any(), any());
    }

    private RemoteRiskSupplementSubmitBo bo() {
        RemoteRiskSupplementSubmitBo bo = new RemoteRiskSupplementSubmitBo();
        bo.setRequestId("REQ-S1");
        bo.setDecisionId(100L);
        bo.setCustomerId(7L);
        bo.setBizId(11L);
        bo.setBizNo("CA100");
        bo.setItemCodes(List.of("INCOME"));
        bo.setContent(Map.of("addressNote", "nueva direccion"));
        RemoteRiskSupplementEvidence evidence = new RemoteRiskSupplementEvidence();
        evidence.setItemCode("INCOME");
        evidence.setEvidenceResourceRef("oss://credit/supplement/7/CA100/income.enc");
        evidence.setEvidenceSha256("a".repeat(64));
        bo.setEvidences(List.of(evidence));
        return bo;
    }

    private RiskReviewAction requestAction() {
        RiskReviewAction action = new RiskReviewAction();
        action.setReviewTaskId(55L);
        action.setDecisionId(100L);
        action.setActionType("REQUEST_SUPPLEMENT");
        action.setSupplementItems("[\"INCOME\"]");
        return action;
    }

    private RiskDecision linkedDecision(Long decisionId) {
        RiskDecision linked = new RiskDecision();
        linked.setDecisionId(decisionId);
        linked.setOriginalDecisionId(100L);
        return linked;
    }

    private RemoteRiskDecisionVo remoteDecision(Long decisionId, String processStatus, String result, boolean finalFlag) {
        RemoteRiskDecisionVo response = new RemoteRiskDecisionVo();
        response.setDecisionId(decisionId);
        response.setProcessStatus(processStatus);
        response.setRiskResult(result);
        response.setFinalFlag(finalFlag);
        return response;
    }
}
