package com.folypay.mall.store.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.folypay.common.core.domain.R;
import com.folypay.mall.store.service.StoreAssistedClaimService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 客户 H5 门店代客订单待认领与认领入口。 */
@Validated
@SaCheckLogin
@RequiredArgsConstructor
@RestController
@RequestMapping("/app/assisted-orders")
public class AppAssistedOrderController {
    private final StoreAssistedClaimService claimService;

    @Data
    public static class ClaimRequest {
        private String requestId;
    }

    @GetMapping("/pending")
    public R<List<StoreAssistedClaimService.PendingClaimItem>> pending() {
        return R.ok(claimService.pendingForCurrentUser());
    }

    @PostMapping("/{orderNo}/claim")
    public R<StoreAssistedClaimService.ClaimResult> claim(@PathVariable String orderNo,
                                                          @RequestBody ClaimRequest request) {
        return R.ok(claimService.claim(orderNo, request == null ? null : request.getRequestId()));
    }
}
