package com.folypay.risk.event;

import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.mapper.RiskActionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 风险处置超时、重试、拒绝与对账状态冲突测试。 */
@ExtendWith(MockitoExtension.class)
class RiskActionApplicationServiceTest {

    @Mock
    private RiskActionMapper actionMapper;
    @Mock
    private RemoteCreditService remoteCreditService;
    @Spy
    private JsonMapper jsonMapper = new JsonMapper();

    @InjectMocks
    private RiskActionApplicationService service;

    @BeforeEach
    void setup() {
        ReflectionTestUtils.setField(service, "remoteCreditService", remoteCreditService);
        lenient().when(actionMapper.updateById(any(RiskAction.class))).thenReturn(1);
        lenient().when(actionMapper.update(any(), any())).thenReturn(1);
    }

    @Test
    void shouldQuerySameRequestAfterTimeoutWithoutExecutingAgain() {
        RiskAction action = action("EXECUTING");
        action.setTimeoutTime(LocalDateTime.now().minusSeconds(1));
        when(actionMapper.selectById(1L)).thenReturn(action);
        when(actionMapper.selectOne(any())).thenReturn(action);
        when(remoteCreditService.getRiskAction("RA1")).thenReturn(receipt("SUCCESS"));

        RiskAction result = service.dispatch(1L);

        assertEquals("SUCCESS", result.getActionStatus());
        assertEquals("MATCHED", result.getReconcileStatus());
        verify(remoteCreditService).getRiskAction("RA1");
        verify(remoteCreditService, never()).executeRiskAction(any());
    }

    @Test
    void shouldRetryTechnicalFailureWithSameRequestId() {
        RiskAction action = action("PENDING");
        when(actionMapper.selectById(1L)).thenReturn(action);
        when(remoteCreditService.executeRiskAction(any())).thenThrow(new RuntimeException("timeout"));
        when(remoteCreditService.getRiskAction("RA1")).thenReturn(null);

        RiskAction result = service.dispatch(1L);

        assertEquals("FAILED", result.getActionStatus());
        assertEquals("RA1", result.getActionRequestId());
        assertNotNull(result.getNextRetryTime());
        verify(remoteCreditService).executeRiskAction(any());
        verify(remoteCreditService).getRiskAction("RA1");
    }

    @Test
    void shouldMoveCreditRejectionToManualInsteadOfSuccess() {
        RiskAction action = action("PENDING");
        when(actionMapper.selectById(1L)).thenReturn(action);
        when(remoteCreditService.executeRiskAction(any())).thenReturn(receipt("REJECTED"));

        RiskAction result = service.dispatch(1L);

        assertEquals("MANUAL", result.getActionStatus());
        assertNotEquals("SUCCESS", result.getActionStatus());
        assertEquals("credit拒绝", result.getCreditRejectReason());
    }

    @Test
    void shouldFlagTerminalConflictWithoutOverwritingSuccess() {
        RiskAction action = action("SUCCESS");
        when(actionMapper.selectOne(any())).thenReturn(action);
        when(remoteCreditService.getRiskAction("RA1")).thenReturn(receipt("REJECTED"));

        RiskAction result = service.reconcile("RA1");

        assertEquals("SUCCESS", result.getActionStatus());
        assertEquals("MISMATCHED", result.getReconcileStatus());
    }

    private RiskAction action(String status) {
        RiskAction action = new RiskAction();
        action.setActionId(1L);
        action.setActionRequestId("RA1");
        action.setActionType("FREEZE");
        action.setActionStatus(status);
        action.setApprovalStatus("NOT_REQUIRED");
        action.setRequestPayload("{}");
        action.setAttemptNo(0);
        action.setRetryCount(0);
        action.setMaxRetryCount(5);
        return action;
    }

    private RemoteCreditActionVo receipt(String status) {
        RemoteCreditActionVo receipt = new RemoteCreditActionVo();
        receipt.setActionRequestId("RA1");
        receipt.setReceiptNo("CR1");
        receipt.setStatus(status);
        receipt.setReason("REJECTED".equals(status) ? "credit拒绝" : null);
        return receipt;
    }
}
