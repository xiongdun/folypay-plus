package com.folypay.credit.core.event;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditInstallmentSupplement;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditInstallmentSupplementMapper;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.service.CreditLimitAdjustService;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.credit.service.impl.InstallmentJourneyServiceImpl;
import com.folypay.credit.service.impl.VersionedCreditGrantServiceImpl;
import com.folypay.risk.api.domain.RemoteRiskDecisionEvent;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditRiskEventServiceTest {

    @Mock
    private CreditOutboxEventMapper outboxEventMapper;
    @Mock
    private CreditApplyMapper creditApplyMapper;
    @Mock
    private CreditApplyVersionMapper creditApplyVersionMapper;
    @Mock
    private LoanApplyMapper loanApplyMapper;
    @Mock
    private CreditInstallmentSupplementMapper supplementMapper;
    @Mock
    private ICreditApplyService creditApplyService;
    @Mock
    private ILoanApplyService loanApplyService;
    @Mock
    private CreditLimitAdjustService creditLimitAdjustService;
    @Mock
    private InstallmentJourneyServiceImpl installmentJourneyService;
    @Mock
    private ICreditOutboxEventService outboxService;

    private final JsonMapper jsonMapper = new JsonMapper();
    private CreditRiskEventService service;

    @BeforeEach
    void setUp() {
        service = new CreditRiskEventService(outboxEventMapper, creditApplyMapper, creditApplyVersionMapper,
            loanApplyMapper, supplementMapper, creditApplyService, loanApplyService, creditLimitAdjustService,
            installmentJourneyService, outboxService, jsonMapper);
        lenient().when(outboxEventMapper.selectList(any())).thenReturn(List.of());
        lenient().when(creditApplyMapper.selectList(any())).thenReturn(List.of());
        lenient().when(creditApplyVersionMapper.selectList(any())).thenReturn(List.of());
        lenient().when(loanApplyMapper.selectList(any())).thenReturn(List.of());
        lenient().when(supplementMapper.selectList(any())).thenReturn(List.of());
    }

    @Test
    void routesLegacyCreditFinalEventAndCompletesOutbox() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA1");
        when(creditApplyMapper.selectList(any())).thenReturn(List.of(apply));
        CreditOutboxEvent outbox = outbox(5L, "CREDIT", "CA1", "PROCESSING");
        when(outboxEventMapper.selectList(any())).thenReturn(List.of(outbox));
        RemoteRiskDecisionVo payload = finalPayload(10L, "CA1", "PASS");

        service.handle(event("DECISION_FINAL", "CREDIT", "CA1", 10L, payload));

        ArgumentCaptor<RiskResult> resultCaptor = ArgumentCaptor.forClass(RiskResult.class);
        verify(creditApplyService).applyRiskResult(eq(1L), resultCaptor.capture());
        assertEquals("PASS", resultCaptor.getValue().getRiskResult());
        assertTrue(resultCaptor.getValue().getFinalFlag());
        verify(outboxService).saveDecision(eq(5L), any(RiskResult.class));
        verify(outboxService).markCompleted(5L);
    }

    @Test
    void routesVersionedCreditByRealRiskRequestId() {
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(20L);
        version.setApplyId(2L);
        version.setRiskRequestId("CA1-V2");
        when(creditApplyVersionMapper.selectList(any())).thenReturn(List.of(version));
        RemoteRiskDecisionVo payload = finalPayload(11L, "CA1-V2", "REJECT");

        service.handle(event("DECISION_FINAL", "CREDIT", "CA1-V2", 11L, payload));

        ArgumentCaptor<RiskResult> resultCaptor = ArgumentCaptor.forClass(RiskResult.class);
        verify(creditApplyService).applyRiskResult(eq(2L), resultCaptor.capture());
        assertEquals("REJECT", resultCaptor.getValue().getRiskResult());
        verify(outboxService, never()).markCompleted(any());
    }

    @Test
    void routesSupplementReassessmentAndSyncsVersionRequestId() {
        CreditInstallmentSupplement supplement = new CreditInstallmentSupplement();
        supplement.setSupplementId(30L);
        supplement.setApplyId(3L);
        supplement.setRiskDecisionId(100L);
        supplement.setReassessmentRequestId("SR-REQ");
        when(supplementMapper.selectList(any())).thenReturn(List.of(supplement));
        CreditApplyVersion version = new CreditApplyVersion();
        version.setVersionId(31L);
        version.setApplyId(3L);
        version.setStatus(VersionedCreditGrantServiceImpl.FROZEN);
        version.setRiskDecisionId(100L);
        version.setRiskRequestId("CA1-V1");
        when(creditApplyVersionMapper.selectLatestByApplyId(3L)).thenReturn(version);
        RemoteRiskDecisionVo payload = finalPayload(200L, "SR-REQ", "PASS");

        service.handle(event("DECISION_FINAL", "CREDIT", "SR-REQ", 200L, payload));

        verify(installmentJourneyService).applyReassessmentResult(eq("SR-REQ"), eq(200L), any(RiskResult.class));
        assertEquals("SR-REQ", version.getRiskRequestId());
        verify(creditApplyVersionMapper).updateById(version);
        verify(creditApplyService).applyRiskResult(eq(3L), any(RiskResult.class));
    }

    @Test
    void routesLoanEventToLoanApply() {
        LoanApply loanApply = new LoanApply();
        loanApply.setLoanApplyId(7L);
        loanApply.setApplyNo("LA1");
        when(loanApplyMapper.selectList(any())).thenReturn(List.of(loanApply));
        RemoteRiskDecisionVo payload = finalPayload(12L, "LA1", "PASS");

        service.handle(event("DECISION_FINAL", "LOAN", "LA1", 12L, payload));

        verify(loanApplyService).applyRiskResult(eq(7L), any(RiskResult.class));
    }

    @Test
    void routesLimitAdjustAndFailureEventMarksOutboxRetry() {
        RemoteRiskDecisionVo payload = finalPayload(13L, "LIM-1", "REJECT");
        payload.setRiskResult("");
        payload.setFinalFlag(false);
        CreditOutboxEvent outbox = outbox(8L, "LIMIT_ADJUST", "LIM-1", "PROCESSING");
        when(outboxEventMapper.selectList(any())).thenReturn(List.of(outbox));

        service.handle(event("DECISION_FAILED", "LIMIT_ADJUST", "LIM-1", 13L, payload));

        ArgumentCaptor<RiskResult> resultCaptor = ArgumentCaptor.forClass(RiskResult.class);
        verify(creditLimitAdjustService).applyRiskResult(eq("LIM-1"), resultCaptor.capture());
        assertEquals("FAIL", resultCaptor.getValue().getProcessStatus());
        verify(outboxService).markRetry(eq(8L), any());
        verify(outboxService, never()).markCompleted(any());
    }

    @Test
    void rejectsPayloadHashMismatchAsPermanentWithoutBusinessWrite() {
        RemoteRiskDecisionEvent event = event("DECISION_FINAL", "CREDIT", "CA1", 10L,
            finalPayload(10L, "CA1", "PASS"));
        event.setPayloadHash("tampered");

        assertThrows(CreditRiskEventService.PermanentEventException.class, () -> service.handle(event));

        verifyNoInteractions(creditApplyService, loanApplyService, creditLimitAdjustService, outboxService);
    }

    private CreditOutboxEvent outbox(Long id, String scene, String requestId, String status) {
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setOutboxId(id);
        event.setSceneCode(scene);
        event.setRequestId(requestId);
        event.setPublishStatus(status);
        return event;
    }

    private RemoteRiskDecisionVo finalPayload(Long decisionId, String requestId, String riskResult) {
        RemoteRiskDecisionVo vo = new RemoteRiskDecisionVo();
        vo.setDecisionId(decisionId);
        vo.setRequestId(requestId);
        vo.setProcessStatus("SUCCESS");
        vo.setRiskResult(riskResult);
        vo.setFinalFlag(true);
        return vo;
    }

    private RemoteRiskDecisionEvent event(String eventType, String scene, String requestId, Long decisionId,
                                          RemoteRiskDecisionVo payload) {
        String json = jsonMapper.writeValueAsString(payload);
        RemoteRiskDecisionEvent event = new RemoteRiskDecisionEvent();
        event.setEventId(eventType + "-" + decisionId + "-1");
        event.setEventType(eventType);
        event.setSceneCode(scene);
        event.setRequestId(requestId);
        event.setDecisionId(decisionId);
        event.setAttemptNo(1);
        event.setPayloadData(json);
        event.setPayloadHash(EncryptUtils.encryptBySha256(json));
        return event;
    }
}
