package com.folypay.credit.core;

import java.math.BigDecimal;

/**
 * 支付通道服务(放款/扣款)
 * 本地模拟实现, 预留真实支付通道(SPEI/OXXO/CARD)扩展点
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface PaymentService {

    /**
     * 放款(SPEI)
     *
     * @param clabe  收款CLABE账户
     * @param amount 放款金额
     * @param billNo 借据编号
     * @return 支付通道流水号
     */
    String disburse(String clabe, BigDecimal amount, String billNo);

    /**
     * 扣款(还款)
     *
     * @param clabe   扣款CLABE账户
     * @param amount  扣款金额
     * @param applyNo 还款申请编号
     * @return 支付通道流水号
     */
    String deduct(String clabe, BigDecimal amount, String applyNo);

}
