package com.folypay.credit;

import com.folypay.credit.domain.ApproveLog;
import com.folypay.credit.domain.vo.ApproveLogVo;
import com.folypay.credit.mapper.ApproveLogMapper;
import com.folypay.credit.service.impl.ApproveLogServiceImpl;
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
 * 审批记录单元测试(记录与查询)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ExtendWith(MockitoExtension.class)
class ApproveLogServiceImplTest {

    @Mock
    private ApproveLogMapper approveLogMapper;

    @InjectMocks
    private ApproveLogServiceImpl approveLogService;

    @Test
    void testRecord() {
        approveLogService.record("CREDIT", 1L, "CA001", "manualAudit", "admin", "APPROVE", "同意");
        ArgumentCaptor<ApproveLog> captor = ArgumentCaptor.forClass(ApproveLog.class);
        verify(approveLogMapper).insert(captor.capture());
        assertEquals("CA001", captor.getValue().getBizNo());
        assertEquals("APPROVE", captor.getValue().getAction());
    }

    @Test
    void testRecordTruncatesOpinionToColumnLength() {
        approveLogService.record("LOAN", 2L, "LA001", "LOAN_RISK", "risk-system", "RISK_FAIL", "x".repeat(800));
        ArgumentCaptor<ApproveLog> captor = ArgumentCaptor.forClass(ApproveLog.class);
        verify(approveLogMapper).insert(captor.capture());
        assertEquals(500, captor.getValue().getOpinion().length());
    }

    @Test
    void testSelectByBiz() {
        when(approveLogMapper.selectVoList(any())).thenReturn(List.of(new ApproveLogVo()));
        List<ApproveLogVo> result = approveLogService.selectByBiz("CREDIT", "CA001");
        assertEquals(1, result.size());
    }

}
