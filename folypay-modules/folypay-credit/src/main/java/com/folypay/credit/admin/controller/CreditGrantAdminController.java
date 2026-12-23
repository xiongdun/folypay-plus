package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.domain.bo.CreditGrantCommandBo;
import com.folypay.credit.admin.domain.bo.CreditReviewDecisionBo;
import com.folypay.credit.admin.domain.vo.CreditAdminReviewVo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.domain.vo.CreditGrantAdminDetailVo;
import com.folypay.credit.admin.service.CreditGrantAdminService;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 信贷管理端授信运营接口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/grant")
public class CreditGrantAdminController extends BaseController {

    private final CreditGrantAdminService grantAdminService;

    @SaCheckPermission("credit:grant:apply:list")
    @GetMapping("/list")
    public R<PageResult<CreditApplyVo>> list(CreditApplyBo bo, PageQuery pageQuery) {
        return R.ok(grantAdminService.page(bo, pageQuery));
    }

    @SaCheckPermission("credit:grant:apply:query")
    @GetMapping("/{applyId}")
    public R<CreditGrantAdminDetailVo> detail(@PathVariable Long applyId) {
        return R.ok(grantAdminService.detail(applyId));
    }

    @SaCheckPermission("credit:grant:apply:approve")
    @Log(title = "授信人工审批通过", businessType = BusinessType.UPDATE)
    @PostMapping("/{applyId}/approve")
    public R<CreditCommandReceiptVo> approve(@PathVariable Long applyId,
                                             @Valid @RequestBody CreditGrantCommandBo bo) {
        return R.ok(grantAdminService.approve(applyId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:grant:apply:approve")
    @Log(title = "授信人工审批拒绝", businessType = BusinessType.UPDATE)
    @PostMapping("/{applyId}/reject")
    public R<CreditCommandReceiptVo> reject(@PathVariable Long applyId,
                                            @Valid @RequestBody CreditGrantCommandBo bo) {
        return R.ok(grantAdminService.reject(applyId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:grant:apply:override:request")
    @Log(title = "授信人工推翻复核申请", businessType = BusinessType.UPDATE)
    @PostMapping("/{applyId}/override/request")
    public R<CreditAdminReviewVo> requestOverride(@PathVariable Long applyId,
                                                  @Valid @RequestBody CreditGrantCommandBo bo) {
        return R.ok(grantAdminService.requestOverride(applyId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:grant:apply:override:review")
    @Log(title = "授信人工推翻复核", businessType = BusinessType.UPDATE)
    @PostMapping("/reviews/{reviewId}/decide")
    public R<CreditAdminReviewVo> decideOverride(@PathVariable Long reviewId,
                                                 @Valid @RequestBody CreditReviewDecisionBo bo) {
        return R.ok(grantAdminService.decideOverride(reviewId, bo, CreditAdminActor.current()));
    }
}
