package com.folypay.credit.service;

import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.CreditCollectionCase;
import com.folypay.credit.domain.CreditCollectionPromise;
import com.folypay.credit.domain.bo.StructuredCollectionRecordBo;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.mapper.CreditCollectionCaseMapper;
import com.folypay.credit.mapper.CreditCollectionPromiseMapper;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("结构化催记与承诺还款生命周期")
class CreditCollectionPromiseAndStructuredServiceTest {

    private final CollectionRecordMapper recordMapper = mock(CollectionRecordMapper.class);
    private final CreditCollectionCaseMapper caseMapper = mock(CreditCollectionCaseMapper.class);
    private final CreditCollectionPromiseMapper promiseMapper = mock(CreditCollectionPromiseMapper.class);
    private final ICreditOutboxEventService outboxService = mock(ICreditOutboxEventService.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private CreditCollectionPromiseService promiseService;
    private CreditCollectionStructuredService structuredService;

    @BeforeEach
    void setUp() {
        promiseService = new CreditCollectionPromiseService(promiseMapper, caseMapper, outboxService);
        structuredService = new CreditCollectionStructuredService(recordMapper, caseMapper, promiseService,
            outboxService, jsonMapper);
        lenient().when(recordMapper.insert(any(CollectionRecord.class))).thenReturn(1);
        lenient().when(promiseMapper.insert(any(CreditCollectionPromise.class))).thenReturn(1);
        lenient().when(promiseMapper.updateById(any(CreditCollectionPromise.class))).thenReturn(1);
        lenient().when(caseMapper.insert(any(CreditCollectionCase.class))).thenReturn(1);
        lenient().when(caseMapper.updateById(any(CreditCollectionCase.class))).thenReturn(1);
        lenient().when(outboxService.enqueuePostloanEvent(any())).thenAnswer(invocation -> null);
    }

    @Test
    @DisplayName("结构化承诺催记创建待跟踪承诺、提升优先级并幂等生成风险事件")
    void shouldCreatePromiseFromStructuredRecordAndBeIdempotent() {
        CreditCollectionCase collectionCase = collectionCase(500L, 100L, 11L, "ASSIGNED", 0);
        when(caseMapper.selectById(500L)).thenReturn(collectionCase);
        when(recordMapper.selectByReceiptNo("CR-REQ-P1")).thenReturn(null);
        AtomicReference<CreditCollectionPromise> promiseRef = new AtomicReference<>();
        when(promiseMapper.insert(any(CreditCollectionPromise.class))).thenAnswer(invocation -> {
            promiseRef.set(invocation.getArgument(0));
            return 1;
        });
        AtomicReference<CollectionRecord> recordRef = new AtomicReference<>();
        when(recordMapper.insert(any(CollectionRecord.class))).thenAnswer(invocation -> {
            recordRef.set(invocation.getArgument(0));
            return 1;
        });
        StructuredCollectionRecordBo bo = request("REQ-P1", 500L, "CALL", "CUSTOMER", "PROMISE_PAY");
        bo.setCustomerId(11L);
        bo.setPromiseDate(LocalDate.now().plusDays(2));
        bo.setPromiseAmount(new BigDecimal("500.00"));
        bo.setNextFollowTime(LocalDateTime.now().plusDays(1));

        CollectionRecord record = structuredService.record(bo, "collector-1");

        ArgumentCaptor<RemoteRiskEventBo> eventCaptor = ArgumentCaptor.forClass(RemoteRiskEventBo.class);
        verify(outboxService).enqueuePostloanEvent(eventCaptor.capture());
        CreditCollectionPromise promise = promiseRef.get();
        RemoteRiskEventBo event = eventCaptor.getValue();
        assertAll(
            () -> assertEquals("PROMISE_PAY", record.getStructuredResult()),
            () -> assertEquals("CR-REQ-P1", record.getReceiptNo()),
            () -> assertEquals(500L, record.getCaseId()),
            () -> assertEquals(new BigDecimal("500.00"), record.getPromiseAmount()),
            () -> assertTrue(record.getStructuredPayload().contains("promiseNo")),
            () -> assertTrue(record.getStructuredPayload().contains("\"contactIdentity\":\"CUSTOMER\"")),
            () -> assertEquals("ACTIVE", promise.getPromiseStatus()),
            () -> assertEquals(LocalDate.now().plusDays(2), promise.getPromiseDate()),
            () -> assertEquals(new BigDecimal("500.00"), promise.getPromiseAmount()),
            () -> assertEquals("PROMISED", collectionCase.getCaseStatus()),
            () -> assertEquals(5, collectionCase.getPriority()),
            () -> assertEquals("COLLECTION_RESULT", event.getEventType()),
            () -> assertEquals("COLLECTION_RESULT:CR-REQ-P1", event.getEventId()),
            () -> assertEquals("PROMISE_PAY", event.getContextSnapshot().get("structuredResult")),
            () -> assertTrue(event.getContextSnapshot().get("structuredPayload").toString()
                .contains(String.valueOf(promise.getPromiseId())))
        );

        when(recordMapper.selectByReceiptNo("CR-REQ-P1")).thenReturn(record);
        CollectionRecord duplicate = structuredService.record(bo, "collector-1");

        assertEquals(record.getRecordId(), duplicate.getRecordId());
        verify(recordMapper, times(1)).insert(any(CollectionRecord.class));
        verify(promiseMapper, times(1)).insert(any(CreditCollectionPromise.class));
        verify(outboxService, times(1)).enqueuePostloanEvent(any());
    }

    @Test
    @DisplayName("非本人或投诉记录保留结构化标记和完整时间线")
    void shouldPreserveNonSelfAndComplaintStructuredFlags() {
        CreditCollectionCase collectionCase = collectionCase(501L, 101L, 12L, "ASSIGNED", 3);
        when(caseMapper.selectById(501L)).thenReturn(collectionCase);
        when(recordMapper.selectByReceiptNo("CR-REQ-C1")).thenReturn(null);
        AtomicReference<CollectionRecord> recordRef = new AtomicReference<>();
        when(recordMapper.insert(any(CollectionRecord.class))).thenAnswer(invocation -> {
            recordRef.set(invocation.getArgument(0));
            return 1;
        });
        StructuredCollectionRecordBo bo = request("REQ-C1", 501L, "CALL", "NON_SELF", "COMPLAINT");
        bo.setCustomerId(12L);
        bo.setRejectReason("投诉态度");

        CollectionRecord record = structuredService.record(bo, "collector-2");

        assertAll(
            () -> assertEquals("COMPLAINT", record.getStructuredResult()),
            () -> assertTrue(record.getStructuredPayload().contains("\"nonSelfFlag\":\"Y\"")),
            () -> assertTrue(record.getStructuredPayload().contains("\"complaintFlag\":\"Y\"")),
            () -> assertTrue(record.getStructuredPayload().contains("\"rejectReason\":\"投诉态度\"")),
            () -> assertEquals(record, recordRef.get())
        );
        verify(promiseMapper, times(0)).insert(any(CreditCollectionPromise.class));
    }

    @Test
    @DisplayName("承诺到期未兑现自动标记违约、提升案件优先级并产生破诺事件")
    void shouldBreakDuePromiseRaisePriorityAndEmitIdempotentEvent() {
        CreditCollectionPromise promise = promise(700L, 502L, 102L, LocalDate.now().minusDays(1),
            "300.00", "ACTIVE");
        CreditCollectionCase collectionCase = collectionCase(502L, 102L, 13L, "PROMISED", 10);
        when(promiseMapper.selectDueActive(LocalDate.now())).thenReturn(List.of(promise));
        when(caseMapper.selectById(502L)).thenReturn(collectionCase);

        List<CreditCollectionPromise> broken = promiseService.evaluateDuePromises(LocalDate.now());

        ArgumentCaptor<RemoteRiskEventBo> eventCaptor = ArgumentCaptor.forClass(RemoteRiskEventBo.class);
        verify(outboxService).enqueuePostloanEvent(eventCaptor.capture());
        RemoteRiskEventBo event = eventCaptor.getValue();
        assertAll(
            () -> assertEquals(1, broken.size()),
            () -> assertEquals("BROKEN", promise.getPromiseStatus()),
            () -> assertNotNull(promise.getBrokenTime()),
            () -> assertEquals(30, collectionCase.getPriority()),
            () -> assertEquals("IN_PROGRESS", collectionCase.getCaseStatus()),
            () -> assertEquals("PROMISE_BROKEN", event.getEventType()),
            () -> assertEquals("PROMISE_BROKEN:" + promise.getPromiseNo(), event.getEventId()),
            () -> assertEquals(promise.getPromiseId(), event.getContextSnapshot().get("promiseId")),
            () -> assertEquals("PROMISE_BROKEN", event.getContextSnapshot().get("collectionResult")),
            () -> assertEquals(30, event.getContextSnapshot().get("casePriority"))
        );
        when(promiseMapper.selectDueActive(LocalDate.now())).thenReturn(List.of());
        assertTrue(promiseService.evaluateDuePromises(LocalDate.now()).isEmpty());
        verify(outboxService, times(1)).enqueuePostloanEvent(any());
    }

    @Test
    @DisplayName("还款核销兑现承诺更新评分依据，承诺取消不产生破诺事件")
    void shouldKeepPromiseOnVerifiedRepaymentAndCancelWithoutBrokenEvent() {
        CreditCollectionPromise promise = promise(701L, 503L, 103L, LocalDate.now().plusDays(1),
            "500.00", "ACTIVE");
        CreditCollectionCase collectionCase = collectionCase(503L, 103L, 14L, "PROMISED", 20);
        when(promiseMapper.selectActiveByLoanContract(103L)).thenReturn(List.of(promise));
        when(caseMapper.selectById(503L)).thenReturn(collectionCase);
        RemoteRiskEventBo repayment = new RemoteRiskEventBo();
        repayment.setEventId("REPAY:1");
        repayment.setEventType("REPAY_VERIFIED");
        repayment.setLoanContractId(103L);
        repayment.setOccurredAt(LocalDateTime.now());
        repayment.setContextSnapshot(Map.of("verifiedAmount", new BigDecimal("600.00")));

        List<CreditCollectionPromise> kept = promiseService.applyRepaymentVerified(repayment);

        ArgumentCaptor<RemoteRiskEventBo> keptCaptor = ArgumentCaptor.forClass(RemoteRiskEventBo.class);
        verify(outboxService).enqueuePostloanEvent(keptCaptor.capture());
        RemoteRiskEventBo keptEvent = keptCaptor.getValue();
        assertAll(
            () -> assertEquals(1, kept.size()),
            () -> assertEquals("KEPT", promise.getPromiseStatus()),
            () -> assertNotNull(promise.getKeptTime()),
            () -> assertEquals(15, collectionCase.getPriority()),
            () -> assertEquals("IN_PROGRESS", collectionCase.getCaseStatus()),
            () -> assertEquals("PROMISE_KEPT", keptEvent.getEventType()),
            () -> assertEquals("PROMISE_KEPT:" + promise.getPromiseNo(), keptEvent.getEventId()),
            () -> assertEquals(new BigDecimal("600.00"), keptEvent.getContextSnapshot().get("repaidAmount"))
        );

        CreditCollectionPromise active = promise(702L, 504L, 104L, LocalDate.now().plusDays(1),
            "200.00", "ACTIVE");
        CreditCollectionCase cancelCase = collectionCase(504L, 104L, 15L, "PROMISED", 10);
        when(promiseMapper.selectById(702L)).thenReturn(active);
        when(caseMapper.selectById(504L)).thenReturn(cancelCase);

        CreditCollectionPromise cancelled = promiseService.cancel(702L, "supervisor", "客户已线下结清");

        assertAll(
            () -> assertEquals("CANCELLED", cancelled.getPromiseStatus()),
            () -> assertEquals("IN_PROGRESS", cancelCase.getCaseStatus()),
            () -> assertTrue(cancelled.getRemark().contains("supervisor"))
        );
        CreditCollectionPromise insufficient = promise(703L, 505L, 105L, LocalDate.now().plusDays(1),
            "800.00", "ACTIVE");
        when(promiseMapper.selectById(703L)).thenReturn(insufficient);
        assertTrue(assertThrows(RuntimeException.class, () -> promiseService.markKept(703L,
            new BigDecimal("100.00"), LocalDateTime.now())).getMessage().contains("未足额"));
        assertEquals("ACTIVE", insufficient.getPromiseStatus());
    }

    private StructuredCollectionRecordBo request(String requestId, Long caseId, String type,
                                                 String identity, String result) {
        StructuredCollectionRecordBo bo = new StructuredCollectionRecordBo();
        bo.setRequestId(requestId);
        bo.setCaseId(caseId);
        bo.setLoanContractId(100L);
        bo.setCollectionType(type);
        bo.setContactIdentity(identity);
        bo.setContactResult(result);
        bo.setContent("沟通记录");
        return bo;
    }

    private CreditCollectionCase collectionCase(Long caseId, Long loanContractId, Long customerId,
                                                String status, int priority) {
        CreditCollectionCase collectionCase = new CreditCollectionCase();
        collectionCase.setCaseId(caseId);
        collectionCase.setCaseNo("CC-" + caseId);
        collectionCase.setLoanContractId(loanContractId);
        collectionCase.setCustomerId(customerId);
        collectionCase.setCaseStatus(status);
        collectionCase.setPriority(priority);
        collectionCase.setOverdueDays(15);
        collectionCase.setRemark("");
        return collectionCase;
    }

    private CreditCollectionPromise promise(Long id, Long caseId, Long loanContractId, LocalDate date,
                                            String amount, String status) {
        CreditCollectionPromise promise = new CreditCollectionPromise();
        promise.setPromiseId(id);
        promise.setPromiseNo("PR-" + id);
        promise.setCaseId(caseId);
        promise.setLoanContractId(loanContractId);
        promise.setCustomerId(14L);
        promise.setPromiseDate(date);
        promise.setPromiseAmount(new BigDecimal(amount));
        promise.setCurrency("MXN");
        promise.setContactChannel("CALL");
        promise.setCollectorId("collector-1");
        promise.setPromiseStatus(status);
        promise.setRemark("");
        return promise;
    }
}
