package com.folypay.credit;

import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.notify.MallNotifyService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.RepaymentPostingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 还款核销必须使用锁定当前读而非普通快照读。 */
@ExtendWith(MockitoExtension.class)
class RepaymentPostingServiceTest {

    @Mock private RepayApplyMapper applyMapper;
    @Mock private RepayScheduleMapper scheduleMapper;
    @Mock private RepayRecordMapper recordMapper;
    @Mock private LoanContractMapper loanContractMapper;
    @Mock private CreditProductMapper productMapper;
    @Mock private CreditFlowChainExecutor flowChainExecutor;
    @Mock private IBizStatusLogService bizStatusLogService;
    @Mock private ICreditOutboxEventService outboxEventService;
    @Mock private MallNotifyService mallNotifyService;

    private RepaymentPostingService service;

    @BeforeEach
    void setUp() {
        service = new RepaymentPostingService(applyMapper, scheduleMapper, recordMapper, loanContractMapper,
            productMapper, flowChainExecutor, bizStatusLogService, outboxEventService, mallNotifyService);
    }

    @Test
    void verifyReadsLockedCurrentApplyInsteadOfSnapshotRead() {
        RepayApply verified = new RepayApply();
        verified.setRepayApplyId(1L);
        verified.setProcessStatus("SUCCESS");
        verified.setBizStatus("VERIFIED");
        when(applyMapper.selectByIdForUpdate(1L)).thenReturn(verified);

        service.verify(1L, null);

        verify(applyMapper).selectByIdForUpdate(1L);
        verify(applyMapper, never()).selectById(1L);
    }
}
