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
     * 商城订单编号(幂等依据, 同一订单重复用信返回首次结果)
     */
    private String mallOrderNo;

    /**
     * 用信金额(分期金额, 等于下单时的申请额度)
     */
    private BigDecimal loanAmount;

    /**
     * 借款期数
     */
    private Integer term;

}
