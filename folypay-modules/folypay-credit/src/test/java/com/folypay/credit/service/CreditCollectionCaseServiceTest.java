package com.folypay.credit.service;

import com.folypay.credit.config.properties.CreditCollectionProperties;
import com.folypay.credit.domain.CreditCollectionAssignStrategy;
import com.folypay.credit.domain.CreditCollectionAssignment;
import com.folypay.credit.domain.CreditCollectionCase;
import com.folypay.credit.domain.bo.CreditCollectionAssignStrategyBo;
import com.folypay.credit.domain.vo.CreditCollectionCaseAssignResultVo;
import com.folypay.credit.mapper.CreditCollectionAssignStrategyMapper;
import com.folypay.credit.mapper.CreditCollectionAssignmentMapper;
import com.folypay.credit.mapper.CreditCollectionCaseMapper;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("催收案件自动分案、容量控制与策略版本留痕")
class CreditCollectionCaseServiceTest {

    private final CreditCollectionCaseMapper caseMapper = mock(CreditCollectionCaseMapper.class);
    private final CreditCollectionAssignmentMapper assignmentMapper = mock(CreditCollectionAssignmentMapper.class);
    private final CreditCollectionAssignStrategyMapper strategyMapper = mock(CreditCollectionAssignStrategyMapper.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final CreditCollectionProperties properties = new CreditCollectionProperties();
    private CreditCollectionCaseService service;

    @BeforeEach
    void setUp() {
        properties.setEnabled(true);
        properties.setAssignmentEnabled(true);
        properties.setConfigurableStrategyEnabled(true);
        properties.setMaxCasesPerCollector(10);
        service = new CreditCollectionCaseService(caseMapper, assignmentMapper, strategyMapper,
            jsonMapper, properties);
        lenient().when(caseMapper.insert(any(CreditCollectionCase.class))).thenReturn(1);
        lenient().when(caseMapper.updateById(any(CreditCollectionCase.class))).thenReturn(1);
        lenient().when(assignmentMapper.insert(any(CreditCollectionAssignment.class))).thenReturn(1);
        lenient().when(strategyMapper.insert(any(CreditCollectionAssignStrategy.class))).thenReturn(1);
        lenient().when(strategyMapper.updateById(any(CreditCollectionAssignStrategy.class))).thenReturn(1);
    }

    @Test
    @DisplayName("逾期事件自动建案并分派，重复事件幂等返回已有案件")
    void shouldAutoCreateAndAssignCaseAndBeIdempotent() {
        CreditCollectionAssignStrategy first = strategy(1L, "S1", "V1", 10,
            "{\"productIds\":[1],\"minOverdueDays\":1}", "c1", "Q1", 5);
        when(strategyMapper.selectActive()).thenReturn(List.of(first));
        AtomicReference<CreditCollectionCase> saved = new AtomicReference<>();
        AtomicReference<CreditCollectionAssignment> savedAssignment = new AtomicReference<>();
        when(caseMapper.selectActiveByLoanContract(100L)).thenReturn(null);
        when(caseMapper.insert(any(CreditCollectionCase.class))).thenAnswer(invocation -> {
            saved.set(invocation.getArgument(0));
            return 1;
        });
        when(assignmentMapper.insert(any(CreditCollectionAssignment.class))).thenAnswer(invocation -> {
            savedAssignment.set(invocation.getArgument(0));
            return 1;
        });
        when(caseMapper.countActiveByOwner(anyString())).thenReturn(0L);
        RemoteRiskEventBo event = overdue("E1", 100L, 1L, 12, "1500", "HIGH");

        CreditCollectionCaseAssignResultVo result = service.handleOverdueEvent(event);

        assertAll(
            () -> assertTrue(result.isAssigned()),
            () -> assertFalse(result.isDuplicate()),
            () -> assertEquals("ASSIGNED", result.getResultCode()),
            () -> assertEquals("ASSIGNED", result.getCollectionCase().getCaseStatus()),
            () -> assertEquals("c1", result.getCollectionCase().getOwnerId()),
            () -> assertEquals("Q1", result.getCollectionCase().getQueueCode()),
            () -> assertEquals("INTERNAL", result.getCollectionCase().getOwnerType()),
            () -> assertEquals("V1", result.getCollectionCase().getStrategyVersion()),
            () -> assertEquals(12, result.getCollectionCase().getOverdueDays()),
            () -> assertEquals(new BigDecimal("1500"), result.getCollectionCase().getOverdueAmount()),
            () -> assertEquals("HIGH", result.getCollectionCase().getRiskLevel()),
            () -> assertNotNull(result.getCollectionCase().getAssignedTime()),
            () -> assertEquals("AUTO", result.getAssignment().getAssignmentType()),
            () -> assertEquals("c1", result.getAssignment().getToOwnerId()),
            () -> assertEquals("Q1", result.getAssignment().getToQueueCode()),
            () -> assertEquals("V1", result.getAssignment().getStrategyVersion()),
            () -> assertTrue(result.getAssignment().getReason().contains("strategyCode=S1"))
        );

        when(caseMapper.selectActiveByLoanContract(100L)).thenReturn(saved.get());
        when(assignmentMapper.selectByCaseId(saved.get().getCaseId())).thenReturn(List.of(savedAssignment.get()));
        CreditCollectionCaseAssignResultVo duplicate = service.handleOverdueEvent(event);

        assertAll(
            () -> assertTrue(duplicate.isDuplicate()),
            () -> assertFalse(duplicate.isAssigned() && "ASSIGNED".equals(duplicate.getResultCode())),
            () -> assertEquals("DUPLICATE", duplicate.getResultCode()),
            () -> assertEquals(saved.get().getCaseId(), duplicate.getCollectionCase().getCaseId()),
            () -> assertEquals("V1", duplicate.getAssignment().getStrategyVersion())
        );
        verify(caseMapper, org.mockito.Mockito.times(1)).insert(any(CreditCollectionCase.class));
        verify(assignmentMapper, org.mockito.Mockito.times(1)).insert(any(CreditCollectionAssignment.class));
    }

    @Test
    @DisplayName("目标容量已满时按策略转派其它队列，全部满容量时保持待分配并告警")
    void shouldTransferWhenCapacityFullAndLeaveUnassignedWhenAllFull() {
        CreditCollectionAssignStrategy full = strategy(1L, "S1", "V1", 10,
            "{\"productIds\":[1]}", "c1", "Q1", 1);
        CreditCollectionAssignStrategy available = strategy(2L, "S2", "V2", 20,
            "{\"productIds\":[1]}", "c2", "Q2", 2);
        CreditCollectionAssignStrategy otherProduct = strategy(3L, "S3", "V3", 5,
            "{\"productIds\":[99]}", "c9", "Q9", 5);
        when(strategyMapper.selectActive()).thenReturn(List.of(otherProduct, full, available));
        when(caseMapper.selectActiveByLoanContract(101L)).thenReturn(null);
        when(caseMapper.selectActiveByLoanContract(102L)).thenReturn(null);
        when(caseMapper.countActiveByOwner("c1")).thenReturn(1L);
        when(caseMapper.countActiveByOwner("c2")).thenReturn(0L, 2L);

        CreditCollectionCaseAssignResultVo transferred = service.handleOverdueEvent(
            overdue("E2", 101L, 1L, 15, "900", "HIGH"));
        CreditCollectionCaseAssignResultVo unassigned = service.handleOverdueEvent(
            overdue("E3", 102L, 1L, 20, "1100", "HIGH"));

        assertAll(
            () -> assertTrue(transferred.isAssigned()),
            () -> assertEquals("c2", transferred.getCollectionCase().getOwnerId()),
            () -> assertEquals("Q2", transferred.getCollectionCase().getQueueCode()),
            () -> assertEquals("V2", transferred.getCollectionCase().getStrategyVersion()),
            () -> assertFalse(unassigned.isAssigned()),
            () -> assertEquals("UNASSIGNED", unassigned.getResultCode()),
            () -> assertEquals("NEW", unassigned.getCollectionCase().getCaseStatus()),
            () -> assertEquals("UNASSIGNED", unassigned.getCollectionCase().getQueueCode()),
            () -> assertEquals("", unassigned.getCollectionCase().getOwnerId()),
            () -> assertTrue(unassigned.getCollectionCase().getRemark().contains("CAPACITY_FULL"))
        );
        verify(assignmentMapper, org.mockito.Mockito.times(1)).insert(any(CreditCollectionAssignment.class));
    }

    @Test
    @DisplayName("已有案件可重新分派并记录原归属、原因与策略版本")
    void shouldReassignCaseWithStrategyVersionHistory() {
        CreditCollectionCase existing = new CreditCollectionCase();
        existing.setCaseId(500L);
        existing.setCaseStatus("ASSIGNED");
        existing.setOwnerId("c1");
        existing.setQueueCode("Q1");
        existing.setStrategyVersion("V1");
        existing.setProductId(1L);
        existing.setOverdueDays(15);
        existing.setOverdueAmount(BigDecimal.valueOf(900));
        existing.setRemark("");
        when(caseMapper.selectById(500L)).thenReturn(existing);
        when(strategyMapper.selectActive()).thenReturn(List.of(
            strategy(1L, "S2", "V2", 20, "{\"productIds\":[1]}", "c2", "Q2", 5)));
        when(caseMapper.countActiveByOwner("c2")).thenReturn(0L);

        CreditCollectionCaseAssignResultVo result = service.reassign(500L, "c2", "supervisor");

        ArgumentCaptor<CreditCollectionAssignment> captor = ArgumentCaptor.forClass(CreditCollectionAssignment.class);
        verify(assignmentMapper).insert(captor.capture());
        CreditCollectionAssignment assignment = captor.getValue();
        assertAll(
            () -> assertTrue(result.isAssigned()),
            () -> assertEquals("REASSIGNED", result.getResultCode()),
            () -> assertEquals("c2", existing.getOwnerId()),
            () -> assertEquals("Q2", existing.getQueueCode()),
            () -> assertEquals("V2", existing.getStrategyVersion()),
            () -> assertEquals("REASSIGN", assignment.getAssignmentType()),
            () -> assertEquals("c1", assignment.getFromOwnerId()),
            () -> assertEquals("Q1", assignment.getFromQueueCode()),
            () -> assertEquals("c2", assignment.getToOwnerId()),
            () -> assertEquals("V2", assignment.getStrategyVersion()),
            () -> assertTrue(assignment.getReason().contains("previousVersion=V1")),
            () -> assertEquals("supervisor", assignment.getAssignedBy())
        );
    }

    @Test
    @DisplayName("分案策略版本化启用并归档旧版本，未审批委外目标被拒绝")
    void shouldVersionStrategyAndRejectUnapprovedOutsourcing() {
        when(strategyMapper.selectByCodeAndVersion("AUTO", "V2")).thenReturn(null);
        CreditCollectionAssignStrategyBo bo = new CreditCollectionAssignStrategyBo();
        bo.setStrategyCode("AUTO");
        bo.setStrategyName("自动分案");
        bo.setVersionNo("V2");
        bo.setConditionJson("{\"productIds\":[1]}");
        bo.setTargetOwnerType("INTERNAL");
        bo.setTargetOwnerId("c1");
        bo.setTargetQueueCode("Q1");
        bo.setMaxCapacity(100);
        bo.setPriority(10);
        CreditCollectionAssignStrategy saved = service.saveStrategy(bo);
        assertEquals("DRAFT", saved.getStrategyStatus());

        CreditCollectionAssignStrategy current = strategy(1L, "AUTO", "V1", 10, "{}", "c1", "Q1", 10);
        current.setStrategyStatus("ACTIVE");
        when(strategyMapper.selectById(saved.getStrategyId())).thenReturn(saved);
        when(strategyMapper.selectActive()).thenReturn(List.of(current));

        CreditCollectionAssignStrategy activated = service.activateStrategy(saved.getStrategyId());

        assertAll(
            () -> assertEquals("ACTIVE", activated.getStrategyStatus()),
            () -> assertNotNull(activated.getEffectiveTime()),
            () -> assertEquals("ARCHIVED", current.getStrategyStatus()),
            () -> assertTrue(current.getRemark().contains("supersededBy=V2"))
        );

        CreditCollectionAssignStrategyBo outsourced = new CreditCollectionAssignStrategyBo();
        outsourced.setStrategyCode("OUT");
        outsourced.setVersionNo("V1");
        outsourced.setConditionJson("{}");
        outsourced.setTargetOwnerType("OUTSOURCED");
        outsourced.setTargetOwnerId("agency-1");
        assertTrue(assertThrows(RuntimeException.class,
            () -> service.saveStrategy(outsourced)).getMessage().contains("委外分案未取得"));
        verify(strategyMapper, org.mockito.Mockito.times(1)).insert(any(CreditCollectionAssignStrategy.class));
    }

    private CreditCollectionAssignStrategy strategy(Long id, String code, String version, int priority,
                                                    String condition, String owner, String queue, int capacity) {
        CreditCollectionAssignStrategy strategy = new CreditCollectionAssignStrategy();
        strategy.setStrategyId(id);
        strategy.setStrategyCode(code);
        strategy.setStrategyName(code);
        strategy.setVersionNo(version);
        strategy.setConditionJson(condition);
        strategy.setTargetOwnerType("INTERNAL");
        strategy.setTargetOwnerId(owner);
        strategy.setTargetQueueCode(queue);
        strategy.setMaxCapacity(capacity);
        strategy.setPriority(priority);
        strategy.setStrategyStatus("ACTIVE");
        strategy.setEffectiveTime(LocalDateTime.now().minusDays(1));
        strategy.setRemark("");
        return strategy;
    }

    private RemoteRiskEventBo overdue(String eventId, Long loanContractId, Long productId,
                                      int overdueDays, String remainAmount, String riskLevel) {
        RemoteRiskEventBo event = new RemoteRiskEventBo();
        event.setEventId(eventId);
        event.setEventType("OVERDUE");
        event.setLoanContractId(loanContractId);
        event.setCustomerId(11L);
        event.setProductId(productId);
        event.setOccurredAt(LocalDateTime.now());
        event.setContextSnapshot(Map.of(
            "overdueDays", overdueDays,
            "remainAmount", new BigDecimal(remainAmount),
            "overdueAmount", new BigDecimal(remainAmount),
            "remainingPeriods", 6,
            "riskLevel", riskLevel,
            "channel", "APP",
            "regionCode", "MX-CMX"));
        return event;
    }
}
