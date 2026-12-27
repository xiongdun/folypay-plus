package com.folypay.mall.credit;

import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import org.apache.dubbo.config.annotation.DubboReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Field;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 商城分期授信报文测试。
 */
@ExtendWith(MockitoExtension.class)
class MallCreditServiceTest {

    @Mock
    private RemoteCreditService remoteCreditService;

    @Test
    void installmentCreditRequestLeavesProductSelectionToCredit() {
        MallCreditService service = service();
        MallOrder order = new MallOrder();
        order.setOrderNo("MO1");
        order.setTotalAmount(new BigDecimal("10000"));
        order.setDownPayment(new BigDecimal("2000"));
        order.setInstallmentAmount(new BigDecimal("8000"));
        order.setInstallmentTerm(12);
        order.setCurrency("MXN");
        RemoteApplyResult response = new RemoteApplyResult();
        response.setApplyNo("CA-1");
        when(remoteCreditService.applyCredit(any())).thenReturn(response);

        String applyNo = service.applyInstallmentCredit(order, new AppOrderCreateBo(), new MallGoodsVo());

        assertEquals("CA-1", applyNo);
        ArgumentCaptor<RemoteApplyMessage> captor = ArgumentCaptor.forClass(RemoteApplyMessage.class);
        verify(remoteCreditService).applyCredit(captor.capture());
        ApplyInfo applyInfo = captor.getValue().getApplyInfo();
        assertNull(applyInfo.getProductId());
        assertEquals(0, new BigDecimal("8000").compareTo(applyInfo.getApplyAmount()));
    }

    @Test
    void loanRequestIdIsPreservedInApplyAndQueryRequests() {
        MallCreditService service = service();
        MallOrder order = new MallOrder();
        order.setOrderNo("MO1");
        order.setLoanRequestId("LRMO1");
        order.setCreditContractNo("CC1");
        order.setInstallmentAmount(new java.math.BigDecimal("8000"));
        order.setInstallmentTerm(12);
        com.folypay.credit.api.domain.RemoteLoanApplyVo response =
            new com.folypay.credit.api.domain.RemoteLoanApplyVo();
        response.setStatus("ACCEPTED");
        when(remoteCreditService.applyLoan(any())).thenReturn(response);
        when(remoteCreditService.getLoanApply("MO1", "LRMO1")).thenReturn(response);

        assertEquals("ACCEPTED", service.applyInstallmentLoan(order).getStatus());
        ArgumentCaptor<com.folypay.credit.api.domain.RemoteLoanApplyBo> captor =
            ArgumentCaptor.forClass(com.folypay.credit.api.domain.RemoteLoanApplyBo.class);
        verify(remoteCreditService).applyLoan(captor.capture());
        assertEquals("LRMO1", captor.getValue().getLoanRequestId());
        assertEquals("ACCEPTED", service.queryInstallmentLoan(order).getStatus());
        verify(remoteCreditService).getLoanApply("MO1", "LRMO1");
    }

    @Test
    void creditCustomerSignalReportsDelegateToRemoteCreditService() {
        MallCreditService service = service();
        var deviceRequest = new com.folypay.credit.api.domain.RemoteCreditDeviceReportBo();
        var behaviorRequest = new com.folypay.credit.api.domain.RemoteCreditBehaviorReportBo();
        var deviceResult = new com.folypay.credit.api.domain.RemoteCreditDeviceReportResult();
        var behaviorResult = new com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo();
        when(remoteCreditService.reportCreditDevice(deviceRequest)).thenReturn(deviceResult);
        when(remoteCreditService.reportCreditBehaviorEvents(behaviorRequest)).thenReturn(behaviorResult);

        assertEquals(deviceResult, service.reportCreditDevice(deviceRequest));
        assertEquals(behaviorResult, service.reportCreditBehaviorEvents(behaviorRequest));
    }

    @Test
    void creditReferenceAllowsProviderExternalTimeoutToReturnStructuredResult() throws Exception {
        Field field = MallCreditService.class.getDeclaredField("remoteCreditService");
        DubboReference reference = field.getAnnotation(DubboReference.class);
        assertNotNull(reference);
        assertTrue(reference.timeout() >= 30000,
            "消费端超时需覆盖信贷侧支付渠道20秒请求超时，避免RPC先超时");
        assertEquals(0, reference.retries(), "支付创建不得因RPC重试重复发起");
    }

    private MallCreditService service() {
        MallCreditService service = new MallCreditService();
        ReflectionTestUtils.setField(service, "remoteCreditService", remoteCreditService);
        return service;
    }
}
