package org.dromara.credit;

import org.dromara.credit.domain.vo.ApproveLogVo;
import org.dromara.credit.domain.vo.BizStatusLogVo;
import org.dromara.credit.domain.vo.CreditLineLogVo;
import org.dromara.credit.domain.vo.FlowNodeLogVo;
import org.dromara.credit.mapper.ApproveLogMapper;
import org.dromara.credit.mapper.BizStatusLogMapper;
import org.dromara.credit.mapper.CollectionRecordMapper;
import org.dromara.credit.mapper.CreditLineLogMapper;
import org.dromara.credit.mapper.FlowNodeLogMapper;
import org.dromara.credit.mapper.LoanContractMapper;
import org.dromara.credit.service.impl.AuditServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 审计回放单元测试(全链路留痕聚合)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ExtendWith(MockitoExtension.class)
class AuditServiceImplTest {

    @Mock
    private FlowNodeLogMapper flowNodeLogMapper;
    @Mock
    private ApproveLogMapper approveLogMapper;
    @Mock
    private BizStatusLogMapper bizStatusLogMapper;
    @Mock
    private CreditLineLogMapper creditLineLogMapper;
    @Mock
    private CollectionRecordMapper collectionRecordMapper;
    @Mock
    private LoanContractMapper loanContractMapper;
    @InjectMocks
    private AuditServiceImpl auditService;

    @Test
    void testTrace() {
        when(flowNodeLogMapper.selectVoList(any())).thenReturn(List.of(new FlowNodeLogVo()));
        when(approveLogMapper.selectVoList(any())).thenReturn(List.of(new ApproveLogVo()));
        when(bizStatusLogMapper.selectVoList(any())).thenReturn(List.of(new BizStatusLogVo()));
        when(creditLineLogMapper.selectVoList(any())).thenReturn(List.of(new CreditLineLogVo()));
        Map<String, Object> result = auditService.trace("CREDIT", "CA001");
        assertTrue(result.containsKey("flowNodes"));
        assertTrue(result.containsKey("approves"));
        assertTrue(result.containsKey("statusLogs"));
        assertTrue(result.containsKey("lineLogs"));
        assertTrue(result.containsKey("collections"));
        assertEquals(1, ((List<?>) result.get("flowNodes")).size());
        assertEquals(1, ((List<?>) result.get("approves")).size());
    }

}
