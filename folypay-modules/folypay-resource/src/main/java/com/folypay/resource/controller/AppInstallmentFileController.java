package com.folypay.resource.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.resource.api.domain.RemoteInstallmentFile;
import com.folypay.resource.service.AppInstallmentFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 商城客户分期影像上传入口，不使用后台system:oss:upload权限。 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app/installment-files")
@SaCheckLogin
public class AppInstallmentFileController {

    private final AppInstallmentFileService fileService;

    /** 上传当前登录客户本人订单的加密影像，不记录multipart正文。 */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<RemoteInstallmentFile> upload(@RequestPart("file") MultipartFile file,
                                           @RequestParam String mallOrderNo,
                                           @RequestParam String evidenceType,
                                           @RequestParam(required = false) String documentHash) {
        Long customerId = LoginHelper.getUserId();
        if (customerId == null) {
            throw new ServiceException("客户登录状态无效");
        }
        return R.ok(fileService.upload(file, mallOrderNo, customerId, evidenceType, documentHash));
    }
}
