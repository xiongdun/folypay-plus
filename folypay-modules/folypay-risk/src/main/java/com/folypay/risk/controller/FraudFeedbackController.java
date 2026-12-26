package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.encrypt.annotation.ApiEncrypt;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.FraudConfirmationBo;
import com.folypay.risk.domain.vo.FraudFeedbackResultVo;
import com.folypay.risk.service.FraudFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 欺诈确认回流接口：确认欺诈后写入观察/挑战名单、欺诈特征与关系风险标记，并回流样本标签。
 */
@Tag(name = "欺诈确认回流管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/fraud/feedback")
public class FraudFeedbackController extends BaseController {

    private final FraudFeedbackService fraudFeedbackService;

    /** 确认一笔决策为欺诈并执行名单、特征、关系与样本标签回流。 */
    @Operation(summary = "确认欺诈并回流名单、特征与样本标签")
    @ApiEncrypt(response = true)
    @SaCheckPermission("risk:fraud:confirm")
    @Log(title = "欺诈确认回流", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/confirm")
    public R<FraudFeedbackResultVo> confirm(@Validated @RequestBody FraudConfirmationBo bo) {
        return R.ok(fraudFeedbackService.confirm(bo, LoginHelper.getUserId(), LoginHelper.getUsername()));
    }
}
