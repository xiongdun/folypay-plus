package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.domain.vo.CreditAuditRiskEvidenceVo;
import com.folypay.credit.admin.domain.vo.CreditAuditTimelineVo;
import com.folypay.credit.admin.service.CreditAuditAdminService;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 信贷管理端贷后/授信审计聚合接口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/audit")
public class CreditAuditAdminController extends BaseController {

    private final CreditAuditAdminService auditAdminService;

    @SaCheckPermission("credit:audit:trace")
    @GetMapping("/timeline/{businessType}/{businessId}")
    public R<CreditAuditTimelineVo> timeline(@PathVariable String businessType,
                                             @PathVariable Long businessId) {
        return R.ok(auditAdminService.timeline(businessType, businessId));
    }

    @SaCheckPermission("credit:audit:evidence")
    @GetMapping("/risk-evidence/{businessType}/{businessId}")
    public R<CreditAuditRiskEvidenceVo> riskEvidence(@PathVariable String businessType,
                                                     @PathVariable Long businessId) {
        return R.ok(auditAdminService.riskEvidence(businessType, businessId, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:audit:evidence")
    @GetMapping("/risk-action/{actionRequestId}")
    public R<RemoteCreditActionVo> riskAction(@PathVariable String actionRequestId) {
        return R.ok(auditAdminService.riskAction(actionRequestId, CreditAdminActor.current()));
    }
}
