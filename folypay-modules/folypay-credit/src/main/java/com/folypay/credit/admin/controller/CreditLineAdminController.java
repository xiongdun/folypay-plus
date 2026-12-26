package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.domain.bo.CreditLineCommandBo;
import com.folypay.credit.admin.domain.bo.CreditReviewDecisionBo;
import com.folypay.credit.admin.domain.vo.CreditAdminReviewVo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.domain.vo.CreditLineAdminDetailVo;
import com.folypay.credit.admin.service.CreditLineAdminService;
import com.folypay.credit.service.CreditLimitAdjustService;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.domain.bo.CreditLimitAdjustBo;
import com.folypay.credit.domain.bo.CreditLineBo;
import com.folypay.credit.domain.vo.CreditLimitAdjustVo;
import com.folypay.credit.domain.vo.CreditLineLogVo;
import com.folypay.credit.domain.vo.CreditLineVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 信贷管理端额度运营接口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/line")
public class CreditLineAdminController extends BaseController {

    private final CreditLineAdminService lineAdminService;
    private final CreditLimitAdjustService limitAdjustService;

    @SaCheckPermission("credit:grant:line:list")
    @GetMapping("/list")
    public R<PageResult<CreditLineVo>> list(CreditLineBo bo, PageQuery pageQuery) {
        return R.ok(lineAdminService.page(bo, pageQuery));
    }

    @SaCheckPermission("credit:grant:line:query")
    @GetMapping("/{lineId}")
    public R<CreditLineAdminDetailVo> detail(@PathVariable Long lineId) {
        return R.ok(lineAdminService.detail(lineId));
    }

    @SaCheckPermission("credit:grant:line:query")
    @GetMapping("/{lineId}/logs")
    public R<List<CreditLineLogVo>> logs(@PathVariable Long lineId) {
        return R.ok(lineAdminService.logs(lineId));
    }

    @SaCheckPermission("credit:grant:line:adjust:request")
    @Log(title = "额度调整复核申请", businessType = BusinessType.UPDATE)
    @PostMapping("/{lineId}/adjust")
    public R<CreditAdminReviewVo> adjust(@PathVariable Long lineId,
                                         @Valid @RequestBody CreditLineCommandBo bo) {
        return R.ok(lineAdminService.requestAdjustment(lineId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:grant:line:adjust:review")
    @Log(title = "额度调整复核", businessType = BusinessType.UPDATE)
    @PostMapping("/reviews/{reviewId}/decide")
    public R<CreditAdminReviewVo> decideAdjustment(@PathVariable Long reviewId,
                                                   @Valid @RequestBody CreditReviewDecisionBo bo) {
        return R.ok(lineAdminService.decideAdjustment(reviewId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:grant:line:adjust:request")
    @Log(title = "额度调整风险决策", businessType = BusinessType.UPDATE)
    @PostMapping("/limit-adjust")
    public R<CreditLimitAdjustVo> limitAdjust(@Valid @RequestBody CreditLimitAdjustBo bo) {
        return R.ok(limitAdjustService.adjust(bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:grant:line:query")
    @GetMapping("/limit-adjust/{requestId}")
    public R<CreditLimitAdjustVo> limitAdjustResult(@PathVariable String requestId) {
        return R.ok(limitAdjustService.query(requestId));
    }

    @SaCheckPermission("credit:grant:line:freeze")
    @Log(title = "额度冻结", businessType = BusinessType.UPDATE)
    @PostMapping("/{lineId}/freeze")
    public R<CreditCommandReceiptVo> freeze(@PathVariable Long lineId,
                                            @Valid @RequestBody CreditLineCommandBo bo) {
        return R.ok(lineAdminService.freeze(lineId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:grant:line:unfreeze")
    @Log(title = "额度解冻", businessType = BusinessType.UPDATE)
    @PostMapping("/{lineId}/unfreeze")
    public R<CreditCommandReceiptVo> unfreeze(@PathVariable Long lineId,
                                              @Valid @RequestBody CreditLineCommandBo bo) {
        return R.ok(lineAdminService.unfreeze(lineId, bo, CreditAdminActor.current()));
    }
}
