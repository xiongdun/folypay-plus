package com.folypay.resource.store;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.system.api.model.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 门店 PC 影像访问入口，员工和门店归属由 mall 逐请求复核。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/store/workbench/files")
@SaCheckLogin
public class StoreWorkbenchFileController {
    private final StoreEvidenceFileService fileService;

    @GetMapping("/url")
    public R<String> temporaryUrl(@RequestParam String mallOrderNo, @RequestParam String resourceRef) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || !"store_user".equals(user.getUserType()) || !"STORE_PC".equals(user.getDeviceType())) {
            throw new ServiceException("门店会话无效");
        }
        return R.ok(fileService.createWorkbenchTemporaryUrl(user.getUserId(), user.getDeptId(), mallOrderNo, resourceRef));
    }
}
