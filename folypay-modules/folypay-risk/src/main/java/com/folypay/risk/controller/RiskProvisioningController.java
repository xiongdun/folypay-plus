package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskCreditAdmissionProvisionBo;
import com.folypay.risk.domain.bo.RiskCandidateProvisionBo;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.MergedVariableSetResult;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.ProvisionResult;
import com.folypay.risk.service.FirstBatchCreditAdmissionProvisioningService.StagedProvisionResult;
import com.folypay.risk.service.FraudVariableInitializationService;
import com.folypay.risk.service.FraudVariableInitializationService.InitializationResult;
import com.folypay.risk.service.CoreVariableInitializationService;
import com.folypay.risk.service.RiskProvisioningStatusService;
import com.folypay.risk.service.RiskProvisioningStatusService.ProvisioningStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 风控基础资产幂等初始化与首批准入发布管理接口。
 */
@Tag(name = "风险资产初始化管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/provisioning")
public class RiskProvisioningController extends BaseController {

    private final FraudVariableInitializationService fraudVariableInitializationService;
    private final CoreVariableInitializationService coreVariableInitializationService;
    private final FirstBatchCreditAdmissionProvisioningService creditAdmissionProvisioningService;
    private final RiskProvisioningStatusService provisioningStatusService;

    /** 幂等初始化反欺诈变量定义、版本与冻结变量集。 */
    @Operation(summary = "初始化反欺诈变量集")
    @SaCheckPermission("risk:variable:publish")
    @Log(title = "反欺诈变量初始化", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/fraud-variables/initialize")
    public R<InitializationResult> initializeFraudVariables() {
        return R.ok(fraudVariableInitializationService.initialize());
    }

    /** 幂等初始化现金贷与分期核心变量、血缘和冻结变量集。 */
    @Operation(summary = "初始化核心变量目录")
    @SaCheckPermission("risk:variable:publish")
    @Log(title = "核心变量初始化", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/core-variables/initialize")
    public R<CoreVariableInitializationService.InitializationResult> initializeCoreVariables() {
        return R.ok(coreVariableInitializationService.initialize());
    }

    /** 查询变量目录初始化与验证覆盖状态。 */
    @Operation(summary = "查询风险变量目录初始化状态")
    @SaCheckPermission(value = {"risk:variable:list", "risk:variable:query"}, mode = SaMode.OR)
    @GetMapping("/status")
    public R<ProvisioningStatus> status() {
        return R.ok(provisioningStatusService.queryStatus());
    }

    /** 幂等发布首批授信准入资产；仅创建影子发布，不替换冠军。 */
    @Operation(summary = "初始化首批授信准入资产")
    @SaCheckPermission(value = {"risk:strategy:approve", "risk:model:deploy"}, mode = SaMode.AND)
    @Log(title = "首批准入资产初始化", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/credit-admission")
    public R<ProvisionResult> initializeCreditAdmission(
        @Validated @RequestBody RiskCreditAdmissionProvisionBo bo) {
        return R.ok(creditAdmissionProvisioningService.provision(bo.toCommand()));
    }

    /** 幂等初始化含反欺诈阶段的授信合并变量集新版本，不覆盖已冻结的历史变量集。 */
    @Operation(summary = "初始化含反欺诈变量的授信合并变量集")
    @SaCheckPermission("risk:variable:publish")
    @Log(title = "授信合并变量集初始化", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/credit-admission/merged-variables")
    public R<MergedVariableSetResult> initializeCreditAdmissionMergedVariables() {
        return R.ok(creditAdmissionProvisioningService.initializeCreditAdmissionMergedVariables());
    }

    /**
     * 幂等初始化含反欺诈阶段的授信资产：合并变量集、反欺诈模型引用、A卡、含两阶段的
     * CREDIT 策略版本与受控影子发布；不创建独立 FRAUD 场景策略发布、不替换冠军。
     */
    @Operation(summary = "初始化含反欺诈阶段的授信资产")
    @SaCheckPermission(value = {"risk:strategy:approve", "risk:model:deploy"}, mode = SaMode.AND)
    @Log(title = "含反欺诈阶段授信资产初始化", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/credit-admission/with-fraud-stage")
    public R<StagedProvisionResult> initializeCreditAdmissionWithFraudStage(
        @Validated @RequestBody RiskCreditAdmissionProvisionBo bo) {
        return R.ok(creditAdmissionProvisioningService.provisionWithFraudStage(bo.toCommand(),
            bo.getFraudModelVersionId()));
    }

    /** 幂等准备授信A卡与准入策略候选草稿，不生成验证、审批、部署或发布记录。 */
    @Operation(summary = "准备授信准入候选草稿")
    @SaCheckPermission(value = {"risk:model:add", "risk:strategy:add"}, mode = SaMode.AND)
    @Log(title = "授信准入候选草稿", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/credit-admission/drafts")
    public R<FirstBatchCreditAdmissionProvisioningService.CandidateDraftResult> prepareCreditAdmissionDraft(
        @Validated @RequestBody RiskCandidateProvisionBo bo) {
        return R.ok(creditAdmissionProvisioningService.prepareCandidateDraft(bo.toRegistration()));
    }
}
