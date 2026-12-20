package com.folypay.credit.service;

/** 支付渠道终态到本地账务/核销/交付联动的幂等门禁。 */
public interface IPaymentPostingService {

    /** 处理已终态交易：成功才做账务副作用，失败/过期只记录业务失败，不生成借贷事实。 */
    void processTerminal(Long paymentOrderId);

    /** 在不回滚原业务失败信息的前提下保存脱敏错误与重试时间。 */
    void markPostingFailed(Long paymentOrderId, String errorCode, String errorSummary);
}
