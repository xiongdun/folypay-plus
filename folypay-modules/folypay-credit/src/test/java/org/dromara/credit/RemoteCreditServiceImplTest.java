package org.dromara.credit;

import org.dromara.credit.api.domain.apply.RemoteApplyMessage;
import org.dromara.credit.api.domain.apply.RemoteApplyResult;
import org.dromara.credit.dubbo.RemoteCreditServiceImpl;
import org.dromara.credit.service.ICreditIntakeService;
import org.dromara.credit.service.ICreditLineService;
import org.dromara.credit.service.ILoanContractService;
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

    @InjectMocks
    private RemoteCreditServiceImpl remoteCreditService;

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
