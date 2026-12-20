package com.folypay.credit.liteflow;

import com.yomahub.liteflow.core.FlowExecutor;
import com.yomahub.liteflow.flow.LiteflowResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** credit 业务服务统一 FlowExecutor 入口契约测试。 */
@ExtendWith(MockitoExtension.class)
class CreditFlowChainExecutorTest {

    @Mock
    private FlowExecutor flowExecutor;

    @Test
    void executesApprovedChainWithBusinessContext() {
        CreditFlowChainExecutor executor = new CreditFlowChainExecutor(flowExecutor);
        CreditFlowContext context = new CreditFlowContext();
        LiteflowResponse response = new LiteflowResponse();
        response.setSuccess(true);
        when(flowExecutor.execute2Resp(CreditFlowChainExecutor.CREDIT_CHAIN, null, context))
            .thenReturn(response);

        assertSame(context, executor.execute(CreditFlowChainExecutor.CREDIT_CHAIN, context));

        verify(flowExecutor).execute2Resp(CreditFlowChainExecutor.CREDIT_CHAIN, null, context);
    }

    @Test
    void propagatesNodeFailureInsteadOfContinuingBusiness() {
        CreditFlowChainExecutor executor = new CreditFlowChainExecutor(flowExecutor);
        CreditFlowContext context = new CreditFlowContext();
        IllegalStateException failure = new IllegalStateException("node failed");
        LiteflowResponse response = new LiteflowResponse();
        response.setSuccess(false);
        response.setCause(failure);
        when(flowExecutor.execute2Resp(CreditFlowChainExecutor.REPAY_CHAIN, null, context))
            .thenReturn(response);

        assertSame(failure, assertThrows(IllegalStateException.class,
            () -> executor.execute(CreditFlowChainExecutor.REPAY_CHAIN, context)));
    }
}
