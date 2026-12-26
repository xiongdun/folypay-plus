package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.RiskListEntry;
import com.folypay.risk.service.RiskListLifecycleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 名单审批与申诉纠正接口。
 */
@Tag(name = "名单审批与申诉生命周期")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/list/lifecycle")
public class RiskListLifecycleController extends BaseController {

    private final RiskListLifecycleService lifecycleService;

    @Operation(summary = "审批永久名单")
    @SaCheckPermission(value = {"risk:list:approve", "risk:blacklist:approve"}, mode = SaMode.OR)
    @Log(title = "永久名单审批", businessType = BusinessType.UPDATE)
    @PostMapping("/{entryId}/approval")
    public R<RiskListEntry> approve(@PathVariable Long entryId, @RequestParam String approver,
                                    @RequestParam boolean approved,
                                    @RequestParam(required = false) String comment) {
        return R.ok(lifecycleService.approvePermanent(entryId, approver, approved, comment));
    }

    @Operation(summary = "提交名单误判申诉")
    @SaCheckPermission(value = {"risk:list:appeal", "risk:blacklist:appeal"}, mode = SaMode.OR)
    @Log(title = "名单误判申诉", businessType = BusinessType.INSERT)
    @PostMapping("/{entryId}/appeal")
    public R<RiskListEntry> appeal(@PathVariable Long entryId, @RequestParam String evidence,
                                   @RequestParam(required = false) String applicant) {
        return R.ok(lifecycleService.submitAppeal(entryId, evidence, applicant));
    }

    @Operation(summary = "复核名单申诉")
    @SaCheckPermission(value = {"risk:list:approve", "risk:blacklist:approve"}, mode = SaMode.OR)
    @Log(title = "名单申诉复核", businessType = BusinessType.UPDATE)
    @PostMapping("/{entryId}/appeal/review")
    public R<RiskListEntry> reviewAppeal(@PathVariable Long entryId, @RequestParam boolean approved,
                                         @RequestParam String reviewer,
                                         @RequestParam(required = false) String reason) {
        return R.ok(lifecycleService.reviewAppeal(entryId, approved, reviewer, reason));
    }
}
