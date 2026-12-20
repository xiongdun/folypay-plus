package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.folypay.common.core.domain.R;
import com.folypay.credit.domain.CreditIdentityCallbackEvent;
import com.folypay.credit.service.IdentityCallbackService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** Kynect/ChromaLive托管活体回跳入口；仅接收已实现协议的回跳参数，不返回任何业务或影像数据。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/integration/identity/kynect")
public class IdentityCallbackController {

    private final IdentityCallbackService callbackService;

    @SaIgnore
    @GetMapping("/return")
    public R<Map<String, Object>> returnFromKynect(@RequestParam("biz_num") String bizNum,
                                                   @RequestParam("request_id") String requestId) {
        CreditIdentityCallbackEvent event = callbackService.acceptKynectReturn(bizNum, requestId);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("accepted", true);
        summary.put("status", event.getStatus());
        return R.ok(summary);
    }
}
