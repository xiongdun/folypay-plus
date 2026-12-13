package org.dromara.credit.controller;

import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.R;
import org.dromara.common.log.annotation.Log;
import org.dromara.common.log.enums.BusinessType;
import org.dromara.common.web.core.BaseController;
import org.dromara.credit.api.domain.apply.RemoteApplyMessage;
import org.dromara.credit.api.domain.apply.RemoteApplyResult;
import org.dromara.credit.service.ICreditIntakeService;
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
