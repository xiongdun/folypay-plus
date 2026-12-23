package com.folypay.credit.core.payment;

import java.util.Map;

/** 回调控制器响应：仅暴露受理/重试摘要，不返回账务明细或原始报文。 */
public record PaymentCallbackOutcome(int httpStatus, Map<String, Object> body) {
}
