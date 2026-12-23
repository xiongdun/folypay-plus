package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.folypay.credit.core.payment.PaymentCallbackOutcome;
import com.folypay.credit.service.IPaymentCallbackService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 仅实现通用 Cashier 回调协议的原样报文入口；由业务服务完成验签和事件先行持久化。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/integration/payment/cashier")
public class PaymentCallbackController {

    private final IPaymentCallbackService callbackService;

    @SaIgnore
    @PostMapping("/callback")
    public ResponseEntity<Map<String, Object>> callback(@RequestBody byte[] rawBody,
                                                         @RequestHeader Map<String, String> headers) {
        PaymentCallbackOutcome outcome = callbackService.acceptCashier(rawBody, headers);
        return ResponseEntity.status(outcome.httpStatus()).body(outcome.body());
    }
}
