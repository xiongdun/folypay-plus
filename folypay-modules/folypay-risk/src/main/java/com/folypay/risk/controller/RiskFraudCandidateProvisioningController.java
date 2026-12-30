package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskCandidateProvisionBo;
import com.folypay.risk.service.FraudBaselineCandidateProvisioningService;
import com.folypay.risk.service.FraudBaselineCandidateProvisioningService.FraudCandidateDraftResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 反欺诈候选评分卡与策略草稿编排入口。 */
@Tag(name = "反欺诈候选资产编排")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/provisioning/fraud-candidate")
public class RiskFraudCandidateProvisioningController extends BaseController {

    private final FraudBaselineCandidateProvisioningService candidateProvisioningService;

    /** 幂等准备反欺诈评分卡与策略草稿，不生成审批、部署或发布记录。 */
    @Operation(summary = "准备反欺诈候选草稿")
    @SaCheckPermission(value = {"risk:model:add", "risk:strategy:add"}, mode = SaMode.AND)
    @Log(title = "反欺诈候选草稿", businessType = BusinessType.INSERT)
    @PostMapping("/drafts")
    public R<FraudCandidateDraftResult> prepareFraudCandidateDraft(
        @Validated @RequestBody RiskCandidateProvisionBo bo) {
        return R.ok(candidateProvisioningService.prepareCandidateDraft(bo.toRegistration()));
    }
}
