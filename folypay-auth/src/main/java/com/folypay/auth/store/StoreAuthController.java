package com.folypay.auth.store;

import cn.dev33.satoken.stp.StpUtil;
import com.folypay.common.core.domain.R;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 门店员工双阶段登录入口。 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/store/auth")
public class StoreAuthController {
    private final StoreAuthService storeAuthService;

    @PostMapping("/login")
    public R<StoreAuthModels.LoginResponse> login(@RequestBody StoreAuthModels.LoginRequest request) {
        return R.ok(storeAuthService.login(request));
    }

    @PostMapping("/select-store")
    public R<StoreAuthModels.StoreSessionResponse> selectStore(@RequestBody StoreAuthModels.SelectStoreRequest request) {
        return R.ok(storeAuthService.selectStore(request));
    }

    @PostMapping("/logout")
    public R<Void> logout() {
        StpUtil.logout();
        return R.ok();
    }
}
