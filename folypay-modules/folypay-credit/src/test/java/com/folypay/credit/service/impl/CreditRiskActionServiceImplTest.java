package com.folypay.credit.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.api.domain.RemoteCreditActionBo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.domain.CreditRiskAction;
import com.folypay.credit.domain.bo.CollectionRecordBo;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.mapper.CreditRiskActionMapper;
import com.folypay.credit.service.CreditRiskStepUpService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICollectionRecordService;
import com.folypay.credit.service.ICreditLineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 风险处置幂等、拒绝回执和请求冲突测试。 */
@ExtendWith(MockitoExtension.class)
class CreditRiskActionServiceImplTest {

    @Mock
    private CreditRiskActionMapper actionMapper;
    @Mock
    private ICreditLineService lineService;
    @Mock
    private ICollectionRecordService collectionRecordService;
    @Mock
    private IBizStatusLogService bizStatusLogService;

    private final Map<String, CreditRiskAction> stored = new ConcurrentHashMap<>();
    private CreditRiskActionServiceImpl service;

    @BeforeEach
    void setup() {
        stored.clear();
        when(actionMapper.selectByRequestId(anyString())).thenAnswer(invocation ->
            stored.get(invocation.getArgument(0, String.class)));
        when(actionMapper.insert(any(CreditRiskAction.class))).thenAnswer(invocation -> {
            CreditRiskAction action = invocation.getArgument(0);
            stored.put(action.getActionRequestId(), action);
            return 1;
        });
        when(actionMapper.updateById(any(CreditRiskAction.class))).thenAnswer(invocation -> {
            CreditRiskAction action = invocation.getArgument(0);
            stored.put(action.getActionRequestId(), action);
            return 1;
        });
        service = new CreditRiskActionServiceImpl(actionMapper, lineService, collectionRecordService,
            new JsonMapper(), bizStatusLogService);
    }

    @Test
    void shouldExecuteFreezeUnfreezeAdjustAndCollectionOnlyOncePerRequest() {
        CreditLineVo line = line();
        when(lineService.selectLineByContractId(33L)).thenReturn(line);
        when(lineService.selectLineById(3L)).thenReturn(line);
        when(collectionRecordService.insertRecord(any(CollectionRecordBo.class))).thenReturn(88L);

        RemoteCreditActionBo freeze = command("ACT-F", "FREEZE");
        RemoteCreditActionBo unfreeze = command("ACT-U", "UNFREEZE");
        RemoteCreditActionBo reduce = command("ACT-R", "REDUCE_LIMIT");
        reduce.setAmount(new BigDecimal("8000"));
        RemoteCreditActionBo collection = command("ACT-C", "COLLECTION");

        assertEquals("SUCCESS", service.execute(freeze).getStatus());
        assertEquals("SUCCESS", service.execute(freeze).getStatus());
        assertEquals("SUCCESS", service.execute(unfreeze).getStatus());
        assertEquals("SUCCESS", service.execute(unfreeze).getStatus());
        assertEquals("SUCCESS", service.execute(reduce).getStatus());
        assertEquals("SUCCESS", service.execute(reduce).getStatus());
        RemoteCreditActionVo collectionReceipt = service.execute(collection);
        assertEquals(88L, collectionReceipt.getCollectionRecordId());
        assertEquals(collectionReceipt.getReceiptNo(), service.execute(collection).getReceiptNo());

        verify(lineService, times(1)).freeze(3L, "risk");
        verify(lineService, times(1)).unfreeze(3L, "risk");
        verify(lineService, times(1)).adjustTotal(3L, new BigDecimal("8000"), "risk", "RISK_ACTION", "ACT-R");
        verify(collectionRecordService, times(1)).insertRecord(any());
        assertEquals(4, stored.size());
    }

    @Test
    void shouldIncreaseLimitOnlyWithTargetAboveCurrentLimit() {
        CreditLineVo line = line();
        when(lineService.selectLineByContractId(33L)).thenReturn(line);
        RemoteCreditActionBo increase = command("ACT-I", "INCREASE_LIMIT");
        increase.setAmount(new BigDecimal("12000"));

        RemoteCreditActionVo success = service.execute(increase);

        assertEquals("SUCCESS", success.getStatus());
        verify(lineService).adjustTotal(3L, new BigDecimal("12000"), "risk", "RISK_ACTION", "ACT-I");

        RemoteCreditActionBo invalid = command("ACT-I2", "INCREASE_LIMIT");
        invalid.setAmount(new BigDecimal("9000"));
        RemoteCreditActionVo rejected = service.execute(invalid);
        assertEquals("REJECTED", rejected.getStatus());
        assertTrue(rejected.getReason().contains("高于当前总额度"));
        verify(lineService, times(1)).adjustTotal(any(), any(), any(), any(), any());
    }

    @Test
    void shouldPersistCreditRejectionAndRejectConflictingReuse() {
        CreditLineVo line = line();
        when(lineService.selectLineByContractId(33L)).thenReturn(line);
        doThrow(new ServiceException("目标总额度低于已用额度")).when(lineService)
            .adjustTotal(any(), any(), any(), any(), any());
        RemoteCreditActionBo command = command("ACT-R1", "REDUCE_LIMIT");
        command.setAmount(BigDecimal.ONE);

        RemoteCreditActionVo rejected = service.execute(command);
        assertEquals("REJECTED", rejected.getStatus());
        assertEquals("REJECTED", service.execute(command).getStatus());
        verify(lineService, times(1)).adjustTotal(any(), any(), any(), any(), any());

        command.setAmount(new BigDecimal("9000"));
        RemoteCreditActionVo conflict = service.execute(command);
        assertEquals("REJECTED", conflict.getStatus());
        assertTrue(conflict.getReason().contains("内容不一致"));
        verify(lineService, times(1)).adjustTotal(any(), any(), any(), any(), any());
    }

    @Test
    void shouldExecuteStepUpOnceAndReturnVerificationOrderReceipt() {
        CreditRiskStepUpService stepUpService = mock(CreditRiskStepUpService.class);
        LocalDateTime expireTime = LocalDateTime.now().plusDays(1).withNano(0);
        when(stepUpService.createFromAction(any(RemoteCreditActionBo.class))).thenReturn(
            new CreditRiskStepUpService.StepUpCreationResult(List.of(501L, 502L),
                List.of("LIVENESS", "FACE_MATCH"), 2, expireTime, List.of()));
        ReflectionTestUtils.setField(service, "stepUpService", stepUpService);
        RemoteCreditActionBo command = command("ACT-S1", "STEP_UP");
        command.setDecisionId(88L);
        command.setVerificationTypes(List.of("LIVENESS", "FACE_MATCH"));

        RemoteCreditActionVo first = service.execute(command);
        RemoteCreditActionVo duplicate = service.execute(command);

        assertEquals("SUCCESS", first.getStatus());
        assertEquals(List.of(501L, 502L), first.getVerificationOrderIds());
        assertEquals(List.of("LIVENESS", "FACE_MATCH"), first.getRequiredVerifications());
        assertEquals(2, first.getRemainingAttempts());
        assertEquals(expireTime, first.getVerificationExpireTime());
        assertEquals(first.getReceiptNo(), duplicate.getReceiptNo());
        assertEquals(first.getVerificationOrderIds(), duplicate.getVerificationOrderIds());
        verify(stepUpService, times(1)).createFromAction(any(RemoteCreditActionBo.class));
    }

    private RemoteCreditActionBo command(String id, String type) {
        RemoteCreditActionBo command = new RemoteCreditActionBo();
        command.setActionRequestId(id);
        command.setActionType(type);
        command.setAlertId(77L);
        command.setCustomerId(11L);
        command.setCreditContractId(33L);
        command.setLoanContractId(44L);
        command.setReason("risk");
        return command;
    }

    private CreditLineVo line() {
        CreditLineVo line = new CreditLineVo();
        line.setLineId(3L);
        line.setCustomerId(11L);
        line.setCreditContractId(33L);
        line.setBizStatus("NORMAL");
        line.setTotalAmount(new BigDecimal("10000"));
        line.setAvailableAmount(new BigDecimal("10000"));
        return line;
    }
}
