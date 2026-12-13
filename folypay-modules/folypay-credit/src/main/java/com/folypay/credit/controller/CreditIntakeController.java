package com.folypay.credit.controller;

import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.credit.service.ICreditIntakeService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

}
