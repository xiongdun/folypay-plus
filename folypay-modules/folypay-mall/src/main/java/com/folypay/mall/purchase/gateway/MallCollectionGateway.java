package com.folypay.mall.purchase.gateway;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商城全款渠道边界。实现负责验签、映射渠道最终状态和退款，不把原始敏感报文写入业务表。
 */
public interface MallCollectionGateway {

    /** 适配器编码，例如 CASHIER 或具体收银供应商。 */
    String providerCode();

    boolean supports(String channel);

    Result create(PaymentRequest request);

    Result query(String paymentNo, String businessRequestNo);

    Result refund(RefundRequest request);

    Result queryRefund(String refundNo, String requestNo);

    /** 验签后由渠道控制器解析的标准结果。 */
    record Result(String status, String channelTradeNo, Boolean finalFlag, BigDecimal amount, String currency,
                  BigDecimal receivedAmount, LocalDateTime finalTime, String failureMessage) {
    }

    record PaymentRequest(String paymentNo, String businessRequestNo, String orderNo, Long customerId,
                          BigDecimal amount, String currency, String channel) {
    }

    record RefundRequest(String refundNo, String requestNo, String channelRefundNo, String paymentNo,
                         String orderNo, BigDecimal amount, String currency, String channel) {
    }
}
