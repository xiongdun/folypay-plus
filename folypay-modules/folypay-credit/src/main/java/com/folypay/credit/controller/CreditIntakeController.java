package com.folypay.credit.controller;

import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUpload;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUploadResult;
import com.folypay.credit.service.ICreditBehaviorService;
import com.folypay.credit.service.ICreditIntakeService;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * 授信申请进件入口(REST, 经网关; 面向App/合作方, 非管理端)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/intake")
public class CreditIntakeController extends BaseController {

    private final ICreditIntakeService intakeService;
    private final ICreditBehaviorService behaviorService;

    /**
     * 授信申请进件受理
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Log(title = "授信进件", businessType = BusinessType.INSERT)
    @PostMapping("/apply")
    public R<RemoteApplyResult> apply(@Validated @RequestBody RemoteApplyMessage message) {
        return R.ok(intakeService.applyCredit(message));
    }

    /**
     * 行为数据上传(通讯录/已装应用/位置轨迹/通话记录, 按申请编号关联, 独立于进件报文)
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Log(title = "行为数据上传", businessType = BusinessType.INSERT)
    @PostMapping(value = "/apply/{applyNo}/behavior", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<RemoteBehaviorUploadResult> uploadBehavior(@PathVariable String applyNo,
                                                        @RequestParam String behaviorType,
                                                        @RequestParam Long consentId,
                                                        @RequestParam("file") MultipartFile file) throws IOException {
        RemoteBehaviorUpload request = new RemoteBehaviorUpload();
        request.setApplyNo(applyNo);
        request.setBehaviorType(behaviorType);
        request.setConsentId(consentId);
        request.setFileName(file.getOriginalFilename());
        request.setData(file.getBytes());
        return R.ok(behaviorService.upload(request));
    }

}
