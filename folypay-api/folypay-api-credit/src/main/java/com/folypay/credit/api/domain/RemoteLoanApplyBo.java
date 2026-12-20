package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 远程用信申请请求
 *
 * @author xiongdun
 * @since 2026/12/18
 */
@Data
public class RemoteLoanApplyBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 授信合同编号
     */
    private String creditContractNo;

    /**
     * 商城订单编号(业务归属依据)
     */
    private String mallOrderNo;

    /**
     * 用信请求编号(同一订单交付重试保持不变)
     */
    private String loanRequestId;

    /**
     * 用信金额(分期金额, 等于下单时的申请额度)
     */
    private BigDecimal loanAmount;

    /**
     * 借款期数
     */
    private Integer term;

}
