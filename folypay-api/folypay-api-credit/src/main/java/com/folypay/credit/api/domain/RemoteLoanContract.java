package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 远程用信合同(借据)DTO
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class RemoteLoanContract implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用信合同ID
     */
    private Long loanContractId;

    /**
     * 借据编号
     */
    private String billNo;

    /**
     * 关联授信合同ID
     */
    private Long creditContractId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 放款本金
     */
    private BigDecimal principal;

    /**
     * 币种
     */
    private String currency;

    /**
     * 执行年利率
     */
    private BigDecimal interestRate;

    /**
     * 还款方式
     */
    private String repayMethod;

    /**
     * 借款期数
     */
    private Integer loanTerm;

    /**
     * 总利息
     */
    private BigDecimal totalInterest;

    /**
     * 本息费合计
     */
    private BigDecimal totalAmount;

    /**
     * 合同状态
     */
    private String bizStatus;

}
