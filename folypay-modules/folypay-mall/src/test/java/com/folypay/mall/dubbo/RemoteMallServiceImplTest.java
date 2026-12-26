package com.folypay.mall.dubbo;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.conditions.update.LambdaUpdateChainWrapper;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.integration.foal.service.FoalOutboxService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 商城远程授信与用信结果回写边界测试。 */
@ExtendWith(MockitoExtension.class)
class RemoteMallServiceImplTest {

    @Mock private MallOrderMapper orderMapper;
    @Mock private IMallOrderService orderService;
    @Mock private LambdaCrudChainWrapper<MallOrder, MallOrderVo> orderQuery;
    @Mock private LambdaUpdateChainWrapper<MallOrder> orderUpdate;

    private RemoteMallServiceImpl service;

    @BeforeEach
    void setup() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), MallOrder.class);
        service = new RemoteMallServiceImpl(orderMapper, orderService);
    }

    @Test
    void cancelledOrderIgnoresLateCreditApproval() {
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setStatus(OrderStatusEnum.CANCELLED.getCode());
        when(orderMapper.lambda()).thenReturn(orderQuery);
        when(orderQuery.eq(any(), any())).thenReturn(orderQuery);
        when(orderQuery.one()).thenReturn(order);
        RemoteInstallmentCreditResultBo result = new RemoteInstallmentCreditResultBo();
        result.setOrderNo("MO1");
        result.setResult("APPROVED");

        service.notifyCreditResult(result);

        verify(orderMapper, never()).lambdaUpdate();
        verifyNoInteractions(orderService);
    }

    @Test
    void pendingCreditApprovedRecordsApplyAndContract() {
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderMapper.lambda()).thenReturn(orderQuery);
        when(orderQuery.eq(any(), any())).thenReturn(orderQuery);
        when(orderQuery.one()).thenReturn(order);
        when(orderMapper.lambdaUpdate()).thenReturn(orderUpdate);
        when(orderUpdate.set(any(), any())).thenReturn(orderUpdate);
        when(orderUpdate.eq(any(), any())).thenReturn(orderUpdate);
        when(orderUpdate.update()).thenReturn(true);
        RemoteInstallmentCreditResultBo result = new RemoteInstallmentCreditResultBo();
        result.setOrderNo("MO1");
        result.setApplyNo("CA1");
        result.setCreditContractNo("CC1");
        result.setResult("APPROVED");

        service.notifyCreditResult(result);

        verify(orderUpdate).set(any(), eq(OrderStatusEnum.CREDIT_APPROVED.getCode()));
        verify(orderUpdate).set(any(), eq("CA1"));
        verify(orderUpdate).set(any(), eq("CC1"));
        verify(orderUpdate).eq(any(), eq(OrderStatusEnum.PENDING_CREDIT.getCode()));
        verify(orderUpdate).update();
    }

    @Test
    void pendingCreditRejectedRecordsReason() {
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderMapper.lambda()).thenReturn(orderQuery);
        when(orderQuery.eq(any(), any())).thenReturn(orderQuery);
        when(orderQuery.one()).thenReturn(order);
        when(orderMapper.lambdaUpdate()).thenReturn(orderUpdate);
        when(orderUpdate.set(any(), any())).thenReturn(orderUpdate);
        when(orderUpdate.eq(any(), any())).thenReturn(orderUpdate);
        when(orderUpdate.update()).thenReturn(true);
        RemoteInstallmentCreditResultBo result = new RemoteInstallmentCreditResultBo();
        result.setOrderNo("MO1");
        result.setApplyNo("CA1");
        result.setResult("REJECTED");
        result.setRejectReason("风险拒绝");

        service.notifyCreditResult(result);

        verify(orderUpdate).set(any(), eq(OrderStatusEnum.CREDIT_REJECTED.getCode()));
        verify(orderUpdate).set(any(), eq("风险拒绝"));
        verify(orderUpdate).update();
    }

    @Test
    void loanResultDelegatesToUnifiedOrderStateMachine() {
        RemoteInstallmentLoanResultBo result = new RemoteInstallmentLoanResultBo();
        result.setOrderNo("MO1");
        result.setLoanRequestId("LRMO1");
        result.setResult("SUCCESS");
        result.setBillNo("LN1");
        result.setMessage("放款成功");

        service.notifyLoanResult(result);

        verify(orderService).applyLoanResult("MO1", "LRMO1", "SUCCESS", "LN1", "放款成功");
        verifyNoInteractions(orderMapper);
    }

    @Test
    void loanSettledCallbackDelegatesToOrderService() {
        RemoteInstallmentLoanSettledBo result = new RemoteInstallmentLoanSettledBo();
        result.setOrderNo("MO1");
        result.setBillNo("LN1");
        result.setMessage("借据已结清");

        service.notifyLoanSettled(result);

        verify(orderService).applyLoanSettled(result);
        verifyNoInteractions(orderMapper);
    }

    @Test
    void approvedFoalOrderQueuesOneContractSignedNotification() {
        FoalOutboxService outbox = mock(FoalOutboxService.class);
        ReflectionTestUtils.setField(service, "foalOutboxService", outbox);
        MallOrder order = new MallOrder();
        order.setOrderId(1L);
        order.setOrderNo("MO1");
        order.setSource("FOAL");
        order.setStatus(OrderStatusEnum.PENDING_CREDIT.getCode());
        when(orderMapper.lambda()).thenReturn(orderQuery);
        when(orderQuery.eq(any(), any())).thenReturn(orderQuery);
        when(orderQuery.one()).thenReturn(order);
        when(orderMapper.lambdaUpdate()).thenReturn(orderUpdate);
        when(orderUpdate.set(any(), any())).thenReturn(orderUpdate);
        when(orderUpdate.eq(any(), any())).thenReturn(orderUpdate);
        when(orderUpdate.update()).thenReturn(true);
        RemoteInstallmentCreditResultBo result = new RemoteInstallmentCreditResultBo();
        result.setOrderNo("MO1");
        result.setApplyNo("CA1");
        result.setCreditContractNo("CC1");
        result.setResult("APPROVED");

        service.notifyCreditResult(result);

        verify(outbox).enqueueContractSigned(eq("MO1"), eq("CC1"), any());
    }
}
