package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 远程额度账户DTO
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class RemoteCreditLine implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 额度账户ID
     */
    private Long lineId;

    /**
     * 关联授信合同ID
     */
    private Long creditContractId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 授信总额度
     */
    private BigDecimal totalAmount;

    /**
     * 已用额度
     */
    private BigDecimal usedAmount;

    /**
     * 可用额度
     */
    private BigDecimal availableAmount;

    /**
     * 冻结额度
     */
    private BigDecimal frozenAmount;

    /**
     * 币种
     */
    private String currency;

    /**
     * 额度状态
     */
    private String bizStatus;

}
