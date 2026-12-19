package com.folypay.mall.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 商城分期授信配置门禁测试。
 */
@ExtendWith(MockitoExtension.class)
class MallCreditServiceTest {

    @Mock
    private RemoteCreditService remoteCreditService;

    @Test
    void invalidProductIdIsRejectedBeforeRemoteCall() {
        for (Long productId : new Long[]{null, 0L, -1L}) {
            MallCreditService service = service(productId);
            ServiceException exception = assertThrows(ServiceException.class,
                () -> service.applyInstallmentCredit(new MallOrder(), new AppOrderCreateBo(), new MallGoodsVo()));
            assertEquals("未配置有效的分期授信产品ID: mall.installment.product-id", exception.getMessage());
        }
        verifyNoInteractions(remoteCreditService);
    }

    @Test
    void validProductIdIsBoundIntoCreditRequest() {
        MallCreditService service = service(101L);
        RemoteApplyResult response = new RemoteApplyResult();
        response.setApplyNo("CA-1");
        when(remoteCreditService.applyCredit(any())).thenReturn(response);

        String applyNo = service.applyInstallmentCredit(new MallOrder(), new AppOrderCreateBo(), new MallGoodsVo());

        assertEquals("CA-1", applyNo);
        ArgumentCaptor<RemoteApplyMessage> captor = ArgumentCaptor.forClass(RemoteApplyMessage.class);
        verify(remoteCreditService).applyCredit(captor.capture());
        ApplyInfo applyInfo = captor.getValue().getApplyInfo();
        assertEquals(101L, applyInfo.getProductId());
    }

    @Test
    void loanRequestIdIsPreservedInApplyAndQueryRequests() {
        MallCreditService service = service(101L);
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

    private MallCreditService service(Long productId) {
        MallInstallmentProperties properties = new MallInstallmentProperties();
        properties.setProductId(productId);
        MallCreditService service = new MallCreditService(properties);
        ReflectionTestUtils.setField(service, "remoteCreditService", remoteCreditService);
        return service;
    }
}
