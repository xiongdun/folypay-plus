package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.yomahub.liteflow.core.FlowExecutor;
import com.yomahub.liteflow.flow.LiteflowResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 使用显式 LiteFlow 规则源执行风险稳定技术主链。
 */
@Component
@RequiredArgsConstructor
public class LiteFlowDecisionChainExecutor implements DecisionChainExecutor {

    private final FlowExecutor flowExecutor;

    @Override
    public void execute(DecisionContext context) {
        LiteflowResponse response = flowExecutor.execute2Resp(CHAIN_ID, null, context);
        if (!response.isSuccess()) {
            Exception cause = response.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new ServiceException(cause == null ? response.getMessage() : cause.getMessage());
        }
    }
}
