package com.folypay.credit;

import com.folypay.credit.domain.BizStatusLog;
import com.folypay.credit.domain.vo.BizStatusLogVo;
import com.folypay.credit.mapper.BizStatusLogMapper;
import com.folypay.credit.service.impl.BizStatusLogServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 单据状态变更记录单元测试(记录与查询)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ExtendWith(MockitoExtension.class)
class BizStatusLogServiceImplTest {

    @Mock
    private BizStatusLogMapper bizStatusLogMapper;

    @InjectMocks
    private BizStatusLogServiceImpl bizStatusLogService;

    @Test
    void testRecord() {
        bizStatusLogService.record("CREDIT", 1L, "CA001", "biz_status", "APPLYING", "EFFECTIVE", "审批通过", "admin");
        ArgumentCaptor<BizStatusLog> captor = ArgumentCaptor.forClass(BizStatusLog.class);
        verify(bizStatusLogMapper).insert(captor.capture());
        assertEquals("APPLYING", captor.getValue().getFromStatus());
        assertEquals("EFFECTIVE", captor.getValue().getToStatus());
    }

    @Test
    void testRecordTransitionPersistsDualStatesAndRelations() {
        bizStatusLogService.recordTransition("CREDIT", 1L, "CA001",
            "PROCESSING", "SUCCESS", "APPLYING", "EFFECTIVE",
            "RISK_FINAL_PASS", "risk-system", 99L, "EVT-001");

        ArgumentCaptor<BizStatusLog> captor = ArgumentCaptor.forClass(BizStatusLog.class);
        verify(bizStatusLogMapper).insert(captor.capture());
        BizStatusLog log = captor.getValue();
        assertEquals("PROCESSING", log.getFromProcessStatus());
        assertEquals("SUCCESS", log.getToProcessStatus());
        assertEquals("APPLYING", log.getFromBizStatus());
        assertEquals("EFFECTIVE", log.getToBizStatus());
        assertEquals("RISK_FINAL_PASS", log.getAction());
        assertEquals("risk-system", log.getOperator());
        assertEquals(99L, log.getRiskDecisionId());
        assertEquals("EVT-001", log.getEventId());
        assertNotNull(log.getOccurredTime());
    }

    @Test
    void testSelectByBiz() {
        when(bizStatusLogMapper.selectVoList(any())).thenReturn(List.of(new BizStatusLogVo()));
        List<BizStatusLogVo> result = bizStatusLogService.selectByBiz("CREDIT", "CA001");
        assertEquals(1, result.size());
    }

}
