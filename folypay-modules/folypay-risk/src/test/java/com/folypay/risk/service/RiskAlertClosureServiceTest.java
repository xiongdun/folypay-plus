package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.bo.RiskAlertClosureBo;
import com.folypay.risk.domain.vo.RiskAlertVo;
import com.folypay.risk.mapper.RiskAlertMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("风险告警闭环处理")
class RiskAlertClosureServiceTest {

    @Mock
    private RiskAlertMapper alertMapper;

    @Spy
    private JsonMapper jsonMapper = JsonMapper.builder().build();

    @InjectMocks
    private RiskAlertClosureService service;

    @Test
    void fullClosureWorkflowRecordsOperatorsTimesAndAuditHistory() {
        RiskAlert alert = alert();
        when(alertMapper.selectById(99L)).thenReturn(alert);
        when(alertMapper.selectVoById(99L)).thenAnswer(inv -> toVo(alert));

        RiskAlertClosureBo confirm = new RiskAlertClosureBo();
        confirm.setCategory("fraud");
        confirm.setNote("确认欺诈类告警");
        RiskAlertVo confirmed = service.confirm(99L, confirm, 11L, "alice");
        assertEquals("FRAUD", confirmed.getAlertCategory());
        assertEquals("ACKNOWLEDGED", confirmed.getAlertStatus());
        assertEquals(11L, confirmed.getConfirmedBy());
        assertEquals("alice", confirmed.getConfirmedByName());
        assertNotNull(confirmed.getConfirmedTime());

        RiskAlertClosureBo locate = new RiskAlertClosureBo();
        locate.setReason("规则表达式误配");
        locate.setLocatedVersion("S1:2");
        RiskAlertVo located = service.locate(99L, locate, 12L, "bob");
        assertEquals(12L, located.getLocatedBy());
        assertEquals("规则表达式误配", located.getLocatedReason());
        assertEquals("S1:2", located.getLocatedVersion());
        assertNotNull(located.getLocatedTime());

        RiskAlertClosureBo handle = new RiskAlertClosureBo();
        handle.setAction("回滚规则至S1:1");
        RiskAlertVo handled = service.handle(99L, handle, 13L, "carol");
        assertEquals("HANDLING", handled.getAlertStatus());
        assertEquals(13L, handled.getHandledBy());
        assertEquals("回滚规则至S1:1", handled.getHandledAction());
        assertNotNull(handled.getHandledTime());

        RiskAlertClosureBo recover = new RiskAlertClosureBo();
        recover.setRecovered(true);
        recover.setResult("连续24小时无同类告警");
        RiskAlertVo recovered = service.verifyRecovery(99L, recover, 14L, "dave");
        assertEquals("RECOVERED", recovered.getAlertStatus());
        assertEquals(14L, recovered.getRecoveredBy());
        assertEquals("Y", recovered.getRecoveredFlag());
        assertEquals("连续24小时无同类告警", recovered.getRecoveredResult());
        assertNotNull(recovered.getRecoveredTime());

        RiskAlertClosureBo review = new RiskAlertClosureBo();
        review.setConclusion("规则发布缺少灰度校验，纳入复盘");
        RiskAlertVo closed = service.review(99L, review, 15L, "erin");
        assertEquals("CLOSED", closed.getAlertStatus());
        assertEquals(15L, closed.getReviewedBy());
        assertEquals("规则发布缺少灰度校验，纳入复盘", closed.getReviewConclusion());
        assertNotNull(closed.getReviewedTime());
        assertNotNull(closed.getClosedTime());
        assertTrue(closed.getClosureHistory().contains("\"action\":\"CONFIRM\""));
        assertTrue(closed.getClosureHistory().contains("\"action\":\"LOCATE\""));
        assertTrue(closed.getClosureHistory().contains("\"action\":\"HANDLE\""));
        assertTrue(closed.getClosureHistory().contains("\"action\":\"VERIFY_RECOVERY\""));
        assertTrue(closed.getClosureHistory().contains("\"action\":\"REVIEW\""));
        assertTrue(closed.getClosureHistory().contains("\"operatorName\":\"erin\""));
        verify(alertMapper, org.mockito.Mockito.times(5)).updateById(org.mockito.ArgumentMatchers.any(RiskAlert.class));
    }

    @Test
    void invalidCategoryAndStageOrderAreRejected() {
        RiskAlert alert = alert();
        when(alertMapper.selectById(99L)).thenReturn(alert);

        RiskAlertClosureBo badCategory = new RiskAlertClosureBo();
        badCategory.setCategory("OTHER");
        assertThrows(ServiceException.class, () -> service.confirm(99L, badCategory, 1L, "a"));

        RiskAlertClosureBo locate = new RiskAlertClosureBo();
        locate.setReason("x");
        assertThrows(ServiceException.class, () -> service.locate(99L, locate, 1L, "a"));
        assertThrows(ServiceException.class, () -> service.handle(99L, locate, 1L, "a"));
        assertThrows(ServiceException.class, () -> service.verifyRecovery(99L, locate, 1L, "a"));
        assertThrows(ServiceException.class, () -> service.review(99L, locate, 1L, "a"));

        RiskAlertClosureBo emptyReason = new RiskAlertClosureBo();
        alert.setConfirmedTime(java.time.LocalDateTime.now());
        assertThrows(ServiceException.class, () -> service.locate(99L, emptyReason, 1L, "a"));
        assertNull(alert.getLocatedTime());
        verify(alertMapper, never()).updateById(org.mockito.ArgumentMatchers.any(RiskAlert.class));
    }

    @Test
    void closedAlertIsImmutable() {
        RiskAlert alert = alert();
        alert.setAlertStatus("CLOSED");
        when(alertMapper.selectById(99L)).thenReturn(alert);
        RiskAlertClosureBo bo = new RiskAlertClosureBo();
        bo.setCategory("SYSTEM");
        assertThrows(ServiceException.class, () -> service.confirm(99L, bo, 1L, "a"));
        verify(alertMapper, never()).updateById(org.mockito.ArgumentMatchers.any(RiskAlert.class));
    }

    private RiskAlert alert() {
        RiskAlert alert = new RiskAlert();
        alert.setAlertId(99L);
        alert.setAlertStatus("OPEN");
        return alert;
    }

    private RiskAlertVo toVo(RiskAlert alert) {
        RiskAlertVo vo = new RiskAlertVo();
        vo.setAlertId(alert.getAlertId());
        vo.setAlertStatus(alert.getAlertStatus());
        vo.setAlertCategory(alert.getAlertCategory());
        vo.setConfirmedBy(alert.getConfirmedBy());
        vo.setConfirmedByName(alert.getConfirmedByName());
        vo.setConfirmedTime(alert.getConfirmedTime());
        vo.setLocatedBy(alert.getLocatedBy());
        vo.setLocatedByName(alert.getLocatedByName());
        vo.setLocatedTime(alert.getLocatedTime());
        vo.setLocatedReason(alert.getLocatedReason());
        vo.setLocatedVersion(alert.getLocatedVersion());
        vo.setHandledBy(alert.getHandledBy());
        vo.setHandledByName(alert.getHandledByName());
        vo.setHandledTime(alert.getHandledTime());
        vo.setHandledAction(alert.getHandledAction());
        vo.setRecoveredBy(alert.getRecoveredBy());
        vo.setRecoveredByName(alert.getRecoveredByName());
        vo.setRecoveredTime(alert.getRecoveredTime());
        vo.setRecoveredFlag(alert.getRecoveredFlag());
        vo.setRecoveredResult(alert.getRecoveredResult());
        vo.setReviewedBy(alert.getReviewedBy());
        vo.setReviewedByName(alert.getReviewedByName());
        vo.setReviewedTime(alert.getReviewedTime());
        vo.setReviewConclusion(alert.getReviewConclusion());
        vo.setClosedTime(alert.getClosedTime());
        vo.setClosureHistory(alert.getClosureHistory());
        return vo;
    }
}
