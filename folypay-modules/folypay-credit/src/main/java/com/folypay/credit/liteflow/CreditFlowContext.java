package com.folypay.credit.liteflow;

import lombok.Data;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditCustomer;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;

import java.util.HashMap;
import java.util.Map;

/**
 * 信贷流程上下文(在各审批节点间传递业务数据)
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class CreditFlowContext {

    /**
     * 业务类型(CREDIT授信 LOAN用信 DISBURSE放款 REPAY还款 POSTLOAN贷后)
     */
    private String bizType;

    /**
     * 业务单据ID
     */
    private Long bizId;

    /**
     * 业务单据号
     */
    private String bizNo;

    /**
     * 授信申请
     */
    private CreditApply creditApply;

    /**
     * 用信申请
     */
    private LoanApply loanApply;

    /**
     * 用信合同(借据)
     */
    private LoanContract loanContract;

    /**
     * 产品
     */
    private CreditProduct product;

    /**
     * 客户
     */
    private CreditCustomer customer;

    /**
     * 额度账户
     */
    private CreditLine creditLine;

    /**
     * 节点间传递的扩展数据
     */
    private Map<String, Object> variables = new HashMap<>();

    /**
     * 处理结果
     */
    private Object result;

}
