package com.folypay.mall.store.controller;

import com.folypay.common.core.domain.R;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.store.service.StoreEvidenceService;
import com.folypay.mall.store.service.StoreUploadService;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 公开手机上传入口，只使用单订单上传会话，不要求商城客户登录。 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/store/upload")
public class StoreUploadController {
    public static final String SESSION_HEADER = "X-Store-Upload-Session";
    private final StoreUploadService uploadService;
    private final StoreEvidenceService evidenceService;

    @PostMapping("/exchange")
    public R<StoreWorkbenchModels.ExchangeResponse> exchange(@RequestBody StoreWorkbenchModels.ExchangeRequest request) {
        return R.ok(uploadService.exchange(request));
    }

    @GetMapping("/evidence")
    public R<StoreWorkbenchModels.EvidenceResponse> evidence(@RequestHeader(SESSION_HEADER) String session,
                                                              @RequestParam String orderNo) {
        MallOrder order = uploadService.requireUploadOrder(session, orderNo, "EVIDENCE_READ");
        return R.ok(evidenceService.publicEvidence(order));
    }

    @PutMapping("/evidence")
    public R<StoreWorkbenchModels.EvidenceResponse> save(@RequestHeader(SESSION_HEADER) String session,
                                                          @RequestBody StoreWorkbenchModels.EvidenceRequest request) {
        MallOrder order = uploadService.requireUploadOrder(session, request.getOrderNo(), "EVIDENCE_WRITE");
        return R.ok(evidenceService.saveUploadEvidence(order, request));
    }
}
