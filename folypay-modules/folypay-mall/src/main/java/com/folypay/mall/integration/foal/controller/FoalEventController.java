package com.folypay.mall.integration.foal.controller;

import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.service.FoalInboundEventService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 唯一实际开放的 FOAL 入站回调；网关匿名白名单不替代此处验签。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/integration/foal")
public class FoalEventController {

    private final FoalInboundEventService eventService;

    @PostMapping("/events")
    public ResponseEntity<FoalCallbackResponse> event(
        @RequestHeader(value = "X-Channel-Code", required = false) String channelCode,
        @RequestHeader(value = "X-Api-Key", required = false) String apiKey,
        @RequestHeader(value = "X-Timestamp", required = false) String timestamp,
        @RequestHeader(value = "X-Nonce", required = false) String nonce,
        @RequestHeader(value = "X-Signature", required = false) String signature,
        @RequestHeader(value = "X-Forwarded-Proto", required = false) String forwardedProto,
        @RequestBody(required = false) String body,
        HttpServletRequest request) {
        FoalModels.InboundEvent event = eventService.receive(channelCode, apiKey, timestamp, nonce,
            signature, body, request.isSecure(), forwardedProto);
        int status = "EXCEPTION".equals(event.status()) ? 202 : 200;
        return ResponseEntity.status(status).body(new FoalCallbackResponse(0, event.status(), event.eventId()));
    }

    @ExceptionHandler(FoalCallbackException.class)
    public ResponseEntity<FoalCallbackResponse> callbackError(FoalCallbackException exception) {
        return ResponseEntity.status(exception.getHttpStatus())
            .body(new FoalCallbackResponse(exception.getCode(), "REJECTED", null));
    }

    public record FoalCallbackResponse(Object code, String status, String eventId) {
    }
}
