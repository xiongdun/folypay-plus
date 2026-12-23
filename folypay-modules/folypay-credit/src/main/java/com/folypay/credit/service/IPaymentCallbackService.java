package com.folypay.credit.service;

import com.folypay.credit.core.payment.PaymentCallbackOutcome;

import java.util.Map;

/** 支付回调入口及本地失败恢复。 */
public interface IPaymentCallbackService {

    PaymentCallbackOutcome acceptCashier(byte[] rawBody, Map<String, String> headers);

    /** 只重投已验签持久化事件的本地处理，不再接受外部报文。 */
    int recoverPendingEvents(int batchSize);
}
