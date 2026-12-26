package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.domain.vo.CreditRepayAdminDetailVo;
import com.folypay.credit.admin.service.CreditRepayAdminService;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.domain.bo.RepayApplyBo;
import com.folypay.credit.domain.bo.RepayRecordBo;
import com.folypay.credit.domain.bo.RepayScheduleBo;
import com.folypay.credit.domain.vo.RepayApplyVo;
import com.folypay.credit.domain.vo.RepayRecordVo;
import com.folypay.credit.domain.vo.RepayScheduleVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 信贷管理端还款运营接口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/repayment")
public class CreditRepayAdminController extends BaseController {

    private final CreditRepayAdminService repayAdminService;

    @SaCheckPermission("credit:repay:schedule:list")
    @GetMapping("/schedule/list")
    public R<PageResult<RepayScheduleVo>> scheduleList(RepayScheduleBo bo, PageQuery pageQuery) {
        return R.ok(repayAdminService.schedulePage(bo, pageQuery));
    }

    @SaCheckPermission("credit:repay:schedule:list")
    @GetMapping("/overdue/list")
    public R<PageResult<RepayScheduleVo>> overdueList(RepayScheduleBo bo, PageQuery pageQuery) {
        return R.ok(repayAdminService.overduePage(bo, pageQuery));
    }

    @SaCheckPermission("credit:repay:apply:list")
    @GetMapping("/apply/list")
    public R<PageResult<RepayApplyVo>> applyList(RepayApplyBo bo, PageQuery pageQuery) {
        return R.ok(repayAdminService.applyPage(bo, pageQuery));
    }

    @SaCheckPermission("credit:repay:apply:list")
    @GetMapping("/pending-posting")
    public R<PageResult<RepayApplyVo>> pendingPosting(RepayApplyBo bo, PageQuery pageQuery) {
        return R.ok(repayAdminService.pendingPostingPage(bo, pageQuery));
    }

    @SaCheckPermission("credit:repay:apply:query")
    @GetMapping("/apply/{repayApplyId}")
    public R<CreditRepayAdminDetailVo> detail(@PathVariable Long repayApplyId) {
        return R.ok(repayAdminService.detail(repayApplyId));
    }

    @SaCheckPermission("credit:repay:record:list")
    @GetMapping("/record/list")
    public R<PageResult<RepayRecordVo>> recordList(RepayRecordBo bo, PageQuery pageQuery) {
        return R.ok(repayAdminService.recordPage(bo, pageQuery));
    }

    @SaCheckPermission("credit:repay:apply:verify")
    @Log(title = "还款核销恢复", businessType = BusinessType.UPDATE)
    @PostMapping("/apply/{repayApplyId}/verify")
    public R<CreditCommandReceiptVo> verify(@PathVariable Long repayApplyId,
                                            @Valid @RequestBody CreditAdminCommandBo bo) {
        return R.ok(repayAdminService.verify(repayApplyId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:repay:apply:deduct")
    @Log(title = "还款扣款", businessType = BusinessType.UPDATE)
    @PostMapping("/apply/{repayApplyId}/deduct")
    public R<Map<String, Object>> deduct(@PathVariable Long repayApplyId,
                                         @Valid @RequestBody CreditAdminCommandBo bo) {
        return R.ok(repayAdminService.deduct(repayApplyId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:repay:apply:deduct")
    @Log(title = "还款申请作废", businessType = BusinessType.UPDATE)
    @PostMapping("/apply/{repayApplyId}/cancel")
    public R<CreditCommandReceiptVo> cancel(@PathVariable Long repayApplyId,
                                            @Valid @RequestBody CreditAdminCommandBo bo) {
        return R.ok(repayAdminService.cancel(repayApplyId, bo, CreditAdminActor.current()));
    }
}
