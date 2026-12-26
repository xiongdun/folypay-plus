package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.domain.bo.CreditProductRiskConfigBo;
import com.folypay.credit.domain.vo.CreditProductRiskConfigVo;
import com.folypay.credit.service.CreditProductRiskConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 信贷产品风险配置版本管理接口。 */
@Tag(name = "信贷产品风险配置")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/product/risk-config")
public class CreditProductRiskConfigController extends BaseController {

    private final CreditProductRiskConfigService riskConfigService;

    @Operation(summary = "查询产品风险配置版本列表")
    @SaCheckPermission("credit:product-risk:list")
    @GetMapping("/list")
    public R<List<CreditProductRiskConfigVo>> list(@RequestParam(required = false) Long productId) {
        return R.ok(riskConfigService.list(productId));
    }

    @Operation(summary = "查询产品风险配置版本详情")
    @SaCheckPermission("credit:product-risk:query")
    @GetMapping("/{riskConfigId}")
    public R<CreditProductRiskConfigVo> detail(@PathVariable Long riskConfigId) {
        return R.ok(riskConfigService.detail(riskConfigId));
    }

    @Operation(summary = "创建产品风险配置草稿")
    @SaCheckPermission("credit:product-risk:add")
    @Log(title = "产品风险配置", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<CreditProductRiskConfigVo> create(@RequestBody CreditProductRiskConfigBo bo) {
        return R.ok(riskConfigService.createDraft(bo));
    }

    @Operation(summary = "修改产品风险配置草稿")
    @SaCheckPermission(value = {"credit:product-risk:edit", "credit:product-risk:activate"}, mode = SaMode.OR)
    @Log(title = "产品风险配置", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<CreditProductRiskConfigVo> update(@RequestBody CreditProductRiskConfigBo bo) {
        return R.ok(riskConfigService.updateDraft(bo));
    }

    @Operation(summary = "提交产品风险配置审批")
    @SaCheckPermission(value = {"credit:product-risk:edit", "credit:product-risk:activate"}, mode = SaMode.OR)
    @Log(title = "产品风险配置提交审批", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{riskConfigId}/submit")
    public R<CreditProductRiskConfigVo> submit(@PathVariable Long riskConfigId,
                                               @RequestBody(required = false) CreditProductRiskConfigBo bo) {
        String operator = bo != null && bo.getOperatorId() != null && !bo.getOperatorId().isBlank()
            ? bo.getOperatorId() : CreditAdminActor.current();
        return R.ok(riskConfigService.submit(riskConfigId, operator));
    }

    @Operation(summary = "审批通过产品风险配置")
    @SaCheckPermission("credit:product-risk:approve")
    @Log(title = "产品风险配置审批", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{riskConfigId}/approve")
    public R<CreditProductRiskConfigVo> approve(@PathVariable Long riskConfigId,
                                                @RequestBody(required = false) CreditProductRiskConfigBo bo) {
        String operator = bo != null && bo.getOperatorId() != null && !bo.getOperatorId().isBlank()
            ? bo.getOperatorId() : CreditAdminActor.current();
        return R.ok(riskConfigService.approve(riskConfigId, operator, bo == null ? null : bo.getApprovalOpinion()));
    }

    @Operation(summary = "拒绝产品风险配置")
    @SaCheckPermission("credit:product-risk:approve")
    @Log(title = "产品风险配置拒绝", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{riskConfigId}/reject")
    public R<CreditProductRiskConfigVo> reject(@PathVariable Long riskConfigId,
                                               @RequestBody CreditProductRiskConfigBo bo) {
        return R.ok(riskConfigService.reject(riskConfigId, CreditAdminActor.current(), bo.getApprovalOpinion()));
    }

    @Operation(summary = "回滚产品风险配置版本")
    @SaCheckPermission(value = {"credit:product-risk:edit", "credit:product-risk:activate"}, mode = SaMode.OR)
    @Log(title = "产品风险配置回滚", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{riskConfigId}/rollback")
    public R<CreditProductRiskConfigVo> rollback(@PathVariable Long riskConfigId,
                                                 @RequestBody(required = false) CreditProductRiskConfigBo bo) {
        return R.ok(riskConfigService.rollback(riskConfigId, CreditAdminActor.current(),
            bo == null ? "manual rollback" : bo.getApprovalOpinion()));
    }
}
