package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.mapper.RiskReviewActionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RiskSupplementProjectionServiceTest {

    @Mock
    private RiskReviewTaskMapper reviewTaskMapper;
    @Mock
    private RiskReviewActionMapper reviewActionMapper;

    private JsonMapper jsonMapper;
    private RiskSupplementProjectionService projectionService;

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().findAndAddModules().build();
        projectionService = new RiskSupplementProjectionService(reviewTaskMapper, reviewActionMapper, jsonMapper);
    }

    @Test
    void fillsExistingSupplementFactsAndSerializesWithoutChangingDecision() {
        RemoteRiskDecisionVo response = new RemoteRiskDecisionVo();
        response.setDecisionId(100L);
        response.setRiskResult("SUPPLEMENT");
        LocalDateTime dueTime = LocalDateTime.of(2026, 12, 20, 12, 0);
        LocalDateTime deadline = dueTime.minusMinutes(1);
        RiskReviewTask task = task(11L, 100L, "WAITING_SUPPLEMENT", dueTime);
        RiskReviewAction action = action(11L, 100L, List.of("INCOME", "IDENTITY"), deadline);
        when(reviewTaskMapper.selectList(any())).thenReturn(List.of(task));
        when(reviewActionMapper.selectList(any())).thenReturn(List.of(action));

        projectionService.fill(response);

        assertEquals(List.of("INCOME", "IDENTITY"), response.getSupplementItems());
        assertEquals(deadline, response.getSupplementDeadline());
        assertEquals(dueTime, response.getDueTime());
        assertEquals("WAITING_SUPPLEMENT", response.getReviewStatus());
        assertEquals("SUPPLEMENT", response.getRiskResult());
        RemoteRiskDecisionVo restored = jsonMapper.readValue(jsonMapper.writeValueAsString(response),
            RemoteRiskDecisionVo.class);
        assertEquals(response.getSupplementItems(), restored.getSupplementItems());
        assertEquals(dueTime, restored.getDueTime());
        assertEquals(deadline, restored.getSupplementDeadline());
        assertEquals("WAITING_SUPPLEMENT", restored.getReviewStatus());
        verify(reviewTaskMapper, never()).insert(any(RiskReviewTask.class));
        verify(reviewActionMapper, never()).insert(any(RiskReviewAction.class));
    }

    @Test
    void oldApplicationWithoutReviewTaskDoesNotInheritAnotherSupplement() {
        RemoteRiskDecisionVo oldDecision = new RemoteRiskDecisionVo();
        oldDecision.setDecisionId(200L);
        oldDecision.setRiskResult("PASS");
        when(reviewTaskMapper.selectList(any())).thenReturn(List.of());

        projectionService.fill(oldDecision);

        assertTrue(oldDecision.getSupplementItems().isEmpty());
        assertNull(oldDecision.getDueTime());
        assertNull(oldDecision.getSupplementDeadline());
        assertNull(oldDecision.getReviewStatus());
        verifyNoInteractions(reviewActionMapper);
    }

    @Test
    void taskWithoutRequestActionExposesOnlyRealTaskDeadlineAndStatus() {
        RemoteRiskDecisionVo response = new RemoteRiskDecisionVo();
        response.setDecisionId(100L);
        LocalDateTime dueTime = LocalDateTime.of(2026, 12, 20, 12, 0);
        when(reviewTaskMapper.selectList(any()))
            .thenReturn(List.of(task(11L, 100L, "WAITING_SUPPLEMENT", dueTime)));
        when(reviewActionMapper.selectList(any())).thenReturn(List.of());

        projectionService.fill(response);

        assertTrue(response.getSupplementItems().isEmpty());
        assertEquals(dueTime, response.getDueTime());
        assertNull(response.getSupplementDeadline());
        assertEquals("WAITING_SUPPLEMENT", response.getReviewStatus());
    }

    @Test
    void malformedStoredItemsFailInsteadOfPretendingNoSupplementRequired() {
        RemoteRiskDecisionVo response = new RemoteRiskDecisionVo();
        response.setDecisionId(100L);
        when(reviewTaskMapper.selectList(any())).thenReturn(List.of(task(11L, 100L, "WAITING_SUPPLEMENT", null)));
        RiskReviewAction action = action(11L, 100L, List.of("INCOME"), null);
        action.setSupplementItems("not-json");
        when(reviewActionMapper.selectList(any())).thenReturn(List.of(action));

        assertThrows(ServiceException.class, () -> projectionService.fill(response));
    }

    private RiskReviewTask task(Long taskId, Long decisionId, String status, LocalDateTime dueTime) {
        RiskReviewTask task = new RiskReviewTask();
        task.setReviewTaskId(taskId);
        task.setDecisionId(decisionId);
        task.setTaskStatus(status);
        task.setDueTime(dueTime);
        return task;
    }

    private RiskReviewAction action(Long taskId, Long decisionId, List<String> items, LocalDateTime deadline) {
        RiskReviewAction action = new RiskReviewAction();
        action.setReviewTaskId(taskId);
        action.setDecisionId(decisionId);
        action.setActionType("REQUEST_SUPPLEMENT");
        action.setSupplementItems(jsonMapper.writeValueAsString(items));
        action.setSupplementDeadline(deadline);
        return action;
    }
}
