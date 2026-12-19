package com.folypay.credit;

import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditCancelBo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.credit.dubbo.RemoteCreditServiceImpl;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.ICreditIntakeService;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.ILoanContractService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 信贷远程接口单元测试(进件受理委托)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class RemoteCreditServiceImplTest {

    @Mock
    private ICreditLineService creditLineService;
    @Mock
    private ILoanContractService loanContractService;
    @Mock
    private ICreditIntakeService creditIntakeService;
    @Mock
    private ICreditApplyService creditApplyService;

    @InjectMocks
    private RemoteCreditServiceImpl remoteCreditService;

    @Test
    void testCancelInstallmentCredit_DelegatesToApplyService() {
        RemoteCreditCancelBo request = new RemoteCreditCancelBo();
        RemoteCreditActionVo expected = new RemoteCreditActionVo();
        when(creditApplyService.cancelInstallmentCredit(request)).thenReturn(expected);

        RemoteCreditActionVo result = remoteCreditService.cancelInstallmentCredit(request);

        assertSame(expected, result);
        verify(creditApplyService).cancelInstallmentCredit(request);
    }

    @Test
    void testApplyCredit_DelegatesToIntake() {
        RemoteApplyMessage message = new RemoteApplyMessage();
        RemoteApplyResult expected = RemoteApplyResult.accepted(1L, "CA1", 100L, false);
        when(creditIntakeService.applyCredit(message)).thenReturn(expected);
        RemoteApplyResult result = remoteCreditService.applyCredit(message);
        assertSame(expected, result);
        verify(creditIntakeService).applyCredit(message);
    }

}
