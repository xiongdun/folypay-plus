package com.folypay.job.entity;

import lombok.Data;

import java.math.BigDecimal;

/**
 * BillDTO 类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class BillDTO {

    /**
     * 账单ID
     */
    private Long billId;

    /**
     * 账单渠道
     */
    private String billChannel;

    /**
     * 账单日期
     */
    private String billDate;

    /**
     * 账单金额
     */
    private BigDecimal billAmount;

}
