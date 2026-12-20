package com.folypay.credit.liteflow.disburse;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.PaymentService;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.liteflow.CreditFlowContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

/** 支付节点真实通道调用与异常透传测试。 */
@ExtendWith(MockitoExtension.class)
class PaymentComponentTest {

    @Mock
    private PaymentService paymentService;

    @Test
    void disburseUsesConfiguredChannelAndPersistsReturnedTransaction() {
        LoanContract contract = new LoanContract();
        contract.setBillNo("LN1");
        contract.setPrincipal(new BigDecimal("1000"));
        contract.setDisburseClabe("123456789012345678");
        CreditFlowContext context = new CreditFlowContext();
        context.setBizType("DISBURSE");
        context.setLoanContract(contract);
        when(paymentService.disburse("123456789012345678", new BigDecimal("1000"), "LN1"))
            .thenReturn("CHANNEL-1");

        process(context);

        assertEquals("CHANNEL-1", contract.getDisburseTransNo());
        assertEquals("CHANNEL-1", context.getVariables().get("disburseTransNo"));
    }

    @Test
    void deductFailureIsNotConvertedToMockSuccess() {
        RepayApply apply = new RepayApply();
        apply.setApplyNo("RA1");
        apply.setRepayAmount(new BigDecimal("100"));
        CreditFlowContext context = new CreditFlowContext();
        context.setBizType("REPAY_DEDUCT");
        context.setRepayApply(apply);
        ServiceException failure = new ServiceException("channel unavailable");
        when(paymentService.deduct(null, new BigDecimal("100"), "RA1")).thenThrow(failure);

        ServiceException actual = assertThrows(ServiceException.class, () -> process(context));

        assertSame(failure, actual);
        assertEquals(null, apply.getPaymentTransNo());
    }

    private void process(CreditFlowContext context) {
        PaymentComponent component = spy(new PaymentComponent(paymentService));
        doReturn(context).when(component).getContextBean(CreditFlowContext.class);
        component.process();
    }
}
