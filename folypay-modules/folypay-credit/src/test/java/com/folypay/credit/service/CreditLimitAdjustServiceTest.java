package com.folypay.credit.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditLineLog;
import com.folypay.credit.domain.CreditRiskAction;
import com.folypay.credit.domain.bo.CreditLimitAdjustBo;
import com.folypay.credit.domain.vo.CreditLimitAdjustVo;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineLogMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditRiskActionMapper;
import com.folypay.credit.service.impl.CreditLineServiceImpl;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 额度调整场景端到端：LIMIT_ADJUST 决策、最终结果幂等执行、低于已用拒绝与失败恢复。
 */
@ExtendWith(MockitoExtension.class)
class CreditLimitAdjustServiceTest {

    @Mock
    private CreditRiskActionMapper actionMapper;
    @Mock
    private CreditContractMapper contractMapper;
    @Mock
    private CreditLineMapper lineMapper;
    @Mock
    private CreditLineLogMapper lineLogMapper;
    @Mock
    private RiskService riskService;
    @Mock
    private IBizStatusLogService bizStatusLogService;

    private final Map<String, CreditRiskAction> actions = new LinkedHashMap<>();
    private CreditLine storedLine;
    private CreditContract contract;
    private CreditLineServiceImpl lineService;
    private CreditLimitAdjustService service;

    @BeforeEach
    void setUp() {
        actions.clear();
        storedLine = new CreditLine();
        storedLine.setLineId(3L);
        storedLine.setCreditContractId(33L);
        storedLine.setCustomerId(11L);
        storedLine.setProductId(5L);
        storedLine.setTotalAmount(new BigDecimal("10000"));
        storedLine.setUsedAmount(new BigDecimal("2000"));
        storedLine.setAvailableAmount(new BigDecimal("8000"));
        storedLine.setFrozenAmount(BigDecimal.ZERO);
        storedLine.setCurrency("USD");
        storedLine.setBizStatus("NORMAL");
        storedLine.setVersion(1);

        contract = new CreditContract();
        contract.setContractId(33L);
        contract.setContractNo("CT-33");
        contract.setCustomerId(11L);
        contract.setProductId(5L);
        contract.setCurrency("USD");
        contract.setBizStatus("ACTIVE");

        lenient().when(actionMapper.selectByRequestId(anyString()))
            .thenAnswer(invocation -> actions.get(invocation.getArgument(0, String.class)));
        lenient().when(actionMapper.insert(any(CreditRiskAction.class))).thenAnswer(invocation -> {
            CreditRiskAction action = invocation.getArgument(0);
            actions.put(action.getActionRequestId(), action);
            return 1;
        });
        lenient().when(actionMapper.updateById(any(CreditRiskAction.class))).thenAnswer(invocation -> {
            CreditRiskAction action = invocation.getArgument(0);
            actions.put(action.getActionRequestId(), action);
            return 1;
        });
        lenient().when(contractMapper.selectById(33L)).thenReturn(contract);
        lenient().when(lineMapper.selectById(3L)).thenAnswer(invocation -> copyLine(storedLine));
        lenient().when(lineMapper.updateById(any(CreditLine.class))).thenAnswer(invocation -> applyLine(invocation.getArgument(0)));
        lenient().when(lineLogMapper.insert(any(CreditLineLog.class))).thenReturn(1);

        lineService = new CreditLineServiceImpl(lineMapper, lineLogMapper, bizStatusLogService);
        service = new CreditLimitAdjustService(actionMapper, contractMapper, lineMapper, lineService,
            riskService, bizStatusLogService, JsonMapper.builder().build());
    }

    @Test
    @DisplayName("风险最终通过并建议降额：按建议额度幂等降额并记录原额度、新额度、原因、决策编号与流水")
    void shouldDecreaseLineByFinalPassSuggestionWithAuditAndLog() {
        when(riskService.evaluate(any(RemoteRiskDecisionBo.class))).thenReturn(passResult(901L, "7000", "B"));

        CreditLimitAdjustVo vo = service.adjust(bo("LA-DEC", "8000", "贷后风险降额", "POSTLOAN"), "risk-system");

        assertAll(
            () -> assertEquals("SUCCESS", vo.getStatus()),
            () -> assertFalse(vo.getIdempotentReplay()),
            () -> assertEquals(901L, vo.getDecisionId()),
            () -> assertEquals("PASS", vo.getRiskResult()),
            () -> assertEquals("B", vo.getRiskGrade()),
            () -> assertEquals(new BigDecimal("8000"), vo.getRequestedAmount()),
            () -> assertEquals(new BigDecimal("7000"), vo.getRiskSuggestedAmount()),
            () -> assertEquals(new BigDecimal("10000"), vo.getPreviousAmount()),
            () -> assertEquals(new BigDecimal("7000"), vo.getAdjustedAmount()),
            () -> assertEquals("DECREASE", vo.getLineChangeType()),
            () -> assertEquals(new BigDecimal("7000"), storedLine.getTotalAmount()),
            () -> assertEquals(new BigDecimal("5000"), storedLine.getAvailableAmount()),
            () -> assertEquals(new BigDecimal("2000"), storedLine.getUsedAmount()),
            () -> assertEquals(2, storedLine.getVersion())
        );

        ArgumentCaptor<RemoteRiskDecisionBo> requestCaptor = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(riskService).evaluate(requestCaptor.capture());
        RemoteRiskDecisionBo request = requestCaptor.getValue();
        assertAll(
            () -> assertEquals("LIMIT_ADJUST", request.getSceneCode()),
            () -> assertEquals("LA-DEC", request.getRequestId()),
            () -> assertEquals("CT-33", request.getBizNo()),
            () -> assertEquals(3L, request.getBizId()),
            () -> assertEquals(33L, request.getContextSnapshot().get("contractId")),
            () -> assertEquals(3L, request.getContextSnapshot().get("lineId")),
            () -> assertEquals(0, new BigDecimal("10000").compareTo((BigDecimal) request.getContextSnapshot().get("currentAmount"))),
            () -> assertEquals(0, new BigDecimal("8000").compareTo((BigDecimal) request.getContextSnapshot().get("targetAmount"))),
            () -> assertEquals("POSTLOAN", request.getContextSnapshot().get("source"))
        );

        ArgumentCaptor<CreditLineLog> logCaptor = ArgumentCaptor.forClass(CreditLineLog.class);
        verify(lineLogMapper).insert(logCaptor.capture());
        CreditLineLog log = logCaptor.getValue();
        assertAll(
            () -> assertEquals("ADJUST", log.getChangeType()),
            () -> assertEquals(new BigDecimal("-3000"), log.getChangeAmount()),
            () -> assertEquals(new BigDecimal("10000"), log.getBeforeTotal()),
            () -> assertEquals(new BigDecimal("7000"), log.getAfterTotal()),
            () -> assertEquals("贷后风险降额", log.getChangeReason()),
            () -> assertEquals("LIMIT_ADJUST", log.getRefType()),
            () -> assertEquals("LA-DEC", log.getRefNo())
        );

        CreditRiskAction audit = actions.get("LA-DEC");
        assertAll(
            () -> assertEquals("LIMIT_ADJUST", audit.getActionType()),
            () -> assertEquals("SUCCESS", audit.getActionStatus()),
            () -> assertEquals(901L, audit.getDecisionId()),
            () -> assertEquals(new BigDecimal("10000"), audit.getPreviousAmount()),
            () -> assertEquals(new BigDecimal("7000"), audit.getAdjustedAmount()),
            () -> assertEquals("DECREASE", audit.getLineChangeType()),
            () -> assertTrue(audit.getStructuredResult().contains("901")),
            () -> assertTrue(audit.getStructuredResult().contains("LA-DEC")),
            () -> assertNotNull(audit.getResponsePayload())
        );
        verify(bizStatusLogService).recordTransition(eq("CREDIT_LINE"), eq(3L), eq("CT-33"),
            eq("PROCESSING"), eq("SUCCESS"), eq("NORMAL"), eq("NORMAL"), eq("LIMIT_ADJUST"),
            eq("risk-system"), eq(901L), eq("LA-DEC"));
    }

    @Test
    @DisplayName("风险最终通过并建议提额：按建议额度上调并记录流水")
    void shouldIncreaseLineByFinalPassSuggestion() {
        when(riskService.evaluate(any(RemoteRiskDecisionBo.class))).thenReturn(passResult(902L, "15000", "A"));

        CreditLimitAdjustVo vo = service.adjust(bo("LA-INC", "15000", "履约提额", "POSTLOAN"), "risk-system");

        assertAll(
            () -> assertEquals("SUCCESS", vo.getStatus()),
            () -> assertEquals("INCREASE", vo.getLineChangeType()),
            () -> assertEquals(new BigDecimal("10000"), vo.getPreviousAmount()),
            () -> assertEquals(new BigDecimal("15000"), vo.getAdjustedAmount()),
            () -> assertEquals(new BigDecimal("15000"), storedLine.getTotalAmount()),
            () -> assertEquals(new BigDecimal("13000"), storedLine.getAvailableAmount())
        );
        ArgumentCaptor<CreditLineLog> logCaptor = ArgumentCaptor.forClass(CreditLineLog.class);
        verify(lineLogMapper).insert(logCaptor.capture());
        assertEquals(new BigDecimal("5000"), logCaptor.getValue().getChangeAmount());
        assertEquals("LIMIT_ADJUST", logCaptor.getValue().getRefType());
        assertEquals("LA-INC", logCaptor.getValue().getRefNo());
    }

    @Test
    @DisplayName("请求目标额度低于已用额度时直接拒绝，不发起风险决策也不改变额度")
    void shouldRejectTargetBelowUsedBeforeRiskDecision() {
        CreditLimitAdjustVo vo = service.adjust(bo("LA-LOW", "1500", "违规下调", "MANUAL"), "alice");

        assertAll(
            () -> assertEquals("REJECTED", vo.getStatus()),
            () -> assertFalse(vo.getRetryable()),
            () -> assertTrue(vo.getReason().contains("低于当前已用额度")),
            () -> assertTrue(vo.getReason().contains("1500")),
            () -> assertEquals(new BigDecimal("10000"), vo.getPreviousAmount()),
            () -> assertEquals(new BigDecimal("10000"), vo.getAdjustedAmount()),
            () -> assertEquals("NONE", vo.getLineChangeType()),
            () -> assertEquals(new BigDecimal("10000"), storedLine.getTotalAmount()),
            () -> assertEquals("REJECTED", actions.get("LA-LOW").getActionStatus()),
            () -> assertNull(actions.get("LA-LOW").getDecisionId())
        );
        verifyNoInteractions(riskService);
        verify(lineMapper, never()).updateById(any(CreditLine.class));
        verify(lineLogMapper, never()).insert(any(CreditLineLog.class));
    }

    @Test
    @DisplayName("风险建议额度低于已用额度时拒绝执行并保持额度不变")
    void shouldRejectRiskSuggestedAmountBelowUsed() {
        when(riskService.evaluate(any(RemoteRiskDecisionBo.class))).thenReturn(passResult(903L, "1800", "D"));

        CreditLimitAdjustVo vo = service.adjust(bo("LA-SUGGEST-LOW", "5000", "贷后降额", "POSTLOAN"), "risk-system");

        assertAll(
            () -> assertEquals("REJECTED", vo.getStatus()),
            () -> assertEquals(903L, vo.getDecisionId()),
            () -> assertTrue(vo.getReason().contains("低于当前已用额度")),
            () -> assertEquals(new BigDecimal("10000"), storedLine.getTotalAmount()),
            () -> assertEquals("REJECTED", actions.get("LA-SUGGEST-LOW").getActionStatus())
        );
        verify(lineMapper, never()).updateById(any(CreditLine.class));
        verify(lineLogMapper, never()).insert(any(CreditLineLog.class));
    }

    @Test
    @DisplayName("同一请求重复提交返回首次回执且不重复调整；同请求号不同内容被拒绝")
    void shouldReplayFirstResultAndRejectConflictingReuse() {
        when(riskService.evaluate(any(RemoteRiskDecisionBo.class))).thenReturn(passResult(904L, "9000", "B"));
        CreditLimitAdjustBo bo = bo("LA-IDEMP", "9000", "风险降额", "POSTLOAN");

        CreditLimitAdjustVo first = service.adjust(bo, "risk-system");
        CreditLimitAdjustVo duplicate = service.adjust(bo, "risk-system");
        CreditLimitAdjustBo conflicting = bo("LA-IDEMP", "9500", "风险降额", "POSTLOAN");
        CreditLimitAdjustVo conflict = service.adjust(conflicting, "risk-system");

        assertAll(
            () -> assertEquals("SUCCESS", first.getStatus()),
            () -> assertFalse(first.getIdempotentReplay()),
            () -> assertEquals("SUCCESS", duplicate.getStatus()),
            () -> assertTrue(duplicate.getIdempotentReplay()),
            () -> assertEquals(first.getDecisionId(), duplicate.getDecisionId()),
            () -> assertEquals(first.getAdjustedAmount(), duplicate.getAdjustedAmount()),
            () -> assertEquals("REJECTED", conflict.getStatus()),
            () -> assertTrue(conflict.getReason().contains("内容不一致")),
            () -> assertEquals(new BigDecimal("9000"), storedLine.getTotalAmount())
        );
        verify(riskService, times(1)).evaluate(any(RemoteRiskDecisionBo.class));
        verify(lineMapper, times(1)).updateById(any(CreditLine.class));
        verify(lineLogMapper, times(1)).insert(any(CreditLineLog.class));
        verify(actionMapper, times(1)).updateById(any(CreditRiskAction.class));
        CreditLimitAdjustVo queried = service.query("LA-IDEMP");
        assertEquals("SUCCESS", queried.getStatus());
        assertEquals(new BigDecimal("9000"), queried.getAdjustedAmount());
    }

    @Test
    @DisplayName("风险调用技术失败不调整额度并保留可重试状态，原请求号可恢复最终结果")
    void shouldRecoverFromTechnicalFailureUsingSameRequest() {
        when(riskService.evaluate(any(RemoteRiskDecisionBo.class)))
            .thenThrow(new ServiceException("risk timeout"))
            .thenReturn(passResult(905L, "9000", "B"));
        CreditLimitAdjustBo bo = bo("LA-RETRY", "9000", "风险降额", "POSTLOAN");

        CreditLimitAdjustVo failed = service.adjust(bo, "risk-system");

        assertAll(
            () -> assertEquals("FAILED", failed.getStatus()),
            () -> assertTrue(failed.getRetryable()),
            () -> assertTrue(failed.getReason().contains("risk timeout")),
            () -> assertEquals(new BigDecimal("10000"), storedLine.getTotalAmount()),
            () -> assertEquals("FAILED", actions.get("LA-RETRY").getActionStatus()),
            () -> assertNull(actions.get("LA-RETRY").getDecisionId())
        );
        verify(lineMapper, never()).updateById(any(CreditLine.class));
        verify(lineLogMapper, never()).insert(any(CreditLineLog.class));

        when(riskService.getDecision("LIMIT_ADJUST", "LA-RETRY")).thenReturn(null);
        CreditLimitAdjustVo recovered = service.adjust(bo, "risk-system");

        assertAll(
            () -> assertEquals("SUCCESS", recovered.getStatus()),
            () -> assertTrue(recovered.getIdempotentReplay()),
            () -> assertEquals(905L, recovered.getDecisionId()),
            () -> assertEquals(new BigDecimal("9000"), storedLine.getTotalAmount()),
            () -> assertEquals("SUCCESS", actions.get("LA-RETRY").getActionStatus()),
            () -> assertEquals(905L, actions.get("LA-RETRY").getDecisionId())
        );
        verify(riskService, times(2)).evaluate(any(RemoteRiskDecisionBo.class));
        verify(riskService).getDecision("LIMIT_ADJUST", "LA-RETRY");
        verify(lineMapper, times(1)).updateById(any(CreditLine.class));
        verify(lineLogMapper, times(1)).insert(any(CreditLineLog.class));
        verify(bizStatusLogService).recordTransition(eq("CREDIT_LINE"), eq(3L), eq("CT-33"),
            eq("FAILED"), eq("SUCCESS"), eq("NORMAL"), eq("NORMAL"), eq("LIMIT_ADJUST"),
            eq("risk-system"), eq(905L), eq("LA-RETRY"));
    }

    @Test
    @DisplayName("非最终风险结果不调整额度，恢复查询到最终通过后执行调整")
    void shouldWaitForFinalResultThenApply() {
        RiskResult pending = new RiskResult(680, "MANUAL");
        pending.setDecisionId(906L);
        pending.setFinalFlag(false);
        pending.setProcessStatus("PROCESSING");
        RiskResult approved = passResult(906L, "8500", "B");
        when(riskService.evaluate(any(RemoteRiskDecisionBo.class))).thenReturn(pending);
        when(riskService.getDecision("LIMIT_ADJUST", "LA-PENDING")).thenReturn(approved);
        CreditLimitAdjustBo bo = bo("LA-PENDING", "8500", "人工确认降额", "MANUAL");

        CreditLimitAdjustVo processing = service.adjust(bo, "alice");

        assertAll(
            () -> assertEquals("PROCESSING", processing.getStatus()),
            () -> assertTrue(processing.getRetryable()),
            () -> assertEquals(906L, processing.getDecisionId()),
            () -> assertEquals(new BigDecimal("10000"), storedLine.getTotalAmount())
        );
        verify(lineMapper, never()).updateById(any(CreditLine.class));

        CreditLimitAdjustVo applied = service.adjust(bo, "alice");

        assertAll(
            () -> assertEquals("SUCCESS", applied.getStatus()),
            () -> assertEquals(new BigDecimal("8500"), storedLine.getTotalAmount()),
            () -> assertEquals("DECREASE", applied.getLineChangeType())
        );
        verify(lineMapper, times(1)).updateById(any(CreditLine.class));
        verify(lineLogMapper, times(1)).insert(any(CreditLineLog.class));
        verify(riskService, times(1)).getDecision("LIMIT_ADJUST", "LA-PENDING");
    }

    @Test
    @DisplayName("异步受理返回处理中，事件最终结果按原请求号幂等回写额度且重复事件不重复调额")
    void shouldApplyAsyncResultByRequestIdIdempotently() {
        RiskResult pending = new RiskResult();
        pending.setDecisionId(907L);
        pending.setProcessStatus("PENDING");
        pending.setFinalFlag(false);
        when(riskService.evaluate(any(RemoteRiskDecisionBo.class))).thenReturn(pending);

        CreditLimitAdjustVo accepted = service.adjust(bo("LA-ASYNC", "8500", "异步降额", "POSTLOAN"), "alice");
        assertAll(
            () -> assertEquals("PROCESSING", accepted.getStatus()),
            () -> assertTrue(accepted.getRetryable()),
            () -> assertEquals(907L, accepted.getDecisionId()),
            () -> assertEquals(new BigDecimal("10000"), storedLine.getTotalAmount())
        );
        verify(lineMapper, never()).updateById(any(CreditLine.class));

        RiskResult approved = passResult(907L, "8500", "B");
        CreditLimitAdjustVo applied = service.applyRiskResult("LA-ASYNC", approved);
        assertAll(
            () -> assertEquals("SUCCESS", applied.getStatus()),
            () -> assertEquals(new BigDecimal("8500"), storedLine.getTotalAmount()),
            () -> assertEquals("DECREASE", applied.getLineChangeType())
        );
        CreditLimitAdjustVo duplicate = service.applyRiskResult("LA-ASYNC", approved);
        assertAll(
            () -> assertEquals("SUCCESS", duplicate.getStatus()),
            () -> assertTrue(duplicate.getIdempotentReplay())
        );
        verify(lineMapper, times(1)).updateById(any(CreditLine.class));
        verify(lineLogMapper, times(1)).insert(any(CreditLineLog.class));
    }

    private CreditLimitAdjustBo bo(String requestId, String target, String reason, String source) {
        CreditLimitAdjustBo bo = new CreditLimitAdjustBo();
        bo.setRequestId(requestId);
        bo.setLineId(3L);
        bo.setCreditContractId(33L);
        bo.setCustomerId(11L);
        bo.setTargetAmount(new BigDecimal(target));
        bo.setReason(reason);
        bo.setSource(source);
        return bo;
    }

    private RiskResult passResult(Long decisionId, String suggestedAmount, String grade) {
        RiskResult result = RiskResult.pass(720);
        result.setDecisionId(decisionId);
        result.setGrade(grade);
        RemoteRiskSuggestion suggestion = new RemoteRiskSuggestion();
        suggestion.setAmount(new BigDecimal(suggestedAmount));
        suggestion.setRiskGrade(grade);
        result.setSuggestion(suggestion);
        return result;
    }

    private CreditLine copyLine(CreditLine source) {
        CreditLine copy = new CreditLine();
        copy.setLineId(source.getLineId());
        copy.setCreditContractId(source.getCreditContractId());
        copy.setCustomerId(source.getCustomerId());
        copy.setProductId(source.getProductId());
        copy.setTotalAmount(source.getTotalAmount());
        copy.setUsedAmount(source.getUsedAmount());
        copy.setAvailableAmount(source.getAvailableAmount());
        copy.setFrozenAmount(source.getFrozenAmount());
        copy.setCurrency(source.getCurrency());
        copy.setBizStatus(source.getBizStatus());
        copy.setVersion(source.getVersion());
        return copy;
    }

    private int applyLine(CreditLine update) {
        if (update.getLineId() == null || !Objects.equals(update.getVersion(), storedLine.getVersion())) {
            return 0;
        }
        if (update.getTotalAmount() != null) {
            storedLine.setTotalAmount(update.getTotalAmount());
        }
        if (update.getAvailableAmount() != null) {
            storedLine.setAvailableAmount(update.getAvailableAmount());
        }
        if (update.getUsedAmount() != null) {
            storedLine.setUsedAmount(update.getUsedAmount());
        }
        if (update.getFrozenAmount() != null) {
            storedLine.setFrozenAmount(update.getFrozenAmount());
        }
        if (update.getBizStatus() != null) {
            storedLine.setBizStatus(update.getBizStatus());
        }
        storedLine.setVersion(storedLine.getVersion() + 1);
        return 1;
    }
}
