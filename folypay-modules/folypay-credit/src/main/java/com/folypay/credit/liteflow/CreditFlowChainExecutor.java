package com.folypay.credit.liteflow;

import com.folypay.common.core.exception.ServiceException;
import com.yomahub.liteflow.core.FlowExecutor;
import com.yomahub.liteflow.flow.LiteflowResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * credit 业务主链统一入口，确保业务服务使用经批准的显式 LiteFlow 规则源。
 */
@Component
@RequiredArgsConstructor
public class CreditFlowChainExecutor {

    public static final String CREDIT_CHAIN = "credit_audit_chain";
    public static final String LOAN_CHAIN = "loan_audit_chain";
    public static final String DISBURSE_CHAIN = "disburse_chain";
    public static final String REPAY_DEDUCT_CHAIN = "repay_deduct_chain";
    public static final String REPAY_CHAIN = "repay_chain";
    public static final String POSTLOAN_OVERDUE_CHAIN = "postloan_overdue_chain";
    public static final String POSTLOAN_COLLECTION_CHAIN = "postloan_collection_chain";

    private final FlowExecutor flowExecutor;

    /**
     * 执行指定信贷链并透传节点运行时异常，禁止失败时按成功继续。
     */
    public CreditFlowContext execute(String chainId, CreditFlowContext context) {
        if (context == null) {
            throw new ServiceException("信贷流程上下文不能为空");
        }
        LiteflowResponse response = flowExecutor.execute2Resp(chainId, null, context);
        if (!response.isSuccess()) {
            Exception cause = response.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new ServiceException(cause == null ? response.getMessage() : cause.getMessage());
        }
        return context;
    }
}
