package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.bo.CreditGrantCommandBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.domain.vo.CreditLoanAdminDetailVo;
import com.folypay.credit.admin.service.CreditLoanAdminService;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.domain.bo.LoanApplyBo;
import com.folypay.credit.domain.vo.LoanApplyVo;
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
 * 信贷管理端用信/借据运营接口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/loan")
public class CreditLoanAdminController extends BaseController {

    private final CreditLoanAdminService loanAdminService;

    @SaCheckPermission("credit:loan:apply:list")
    @GetMapping("/list")
    public R<PageResult<LoanApplyVo>> list(LoanApplyBo bo, PageQuery pageQuery) {
        return R.ok(loanAdminService.page(bo, pageQuery));
    }

    @SaCheckPermission("credit:loan:apply:query")
    @GetMapping("/{loanApplyId}")
    public R<CreditLoanAdminDetailVo> detail(@PathVariable Long loanApplyId) {
        return R.ok(loanAdminService.detail(loanApplyId));
    }

    @SaCheckPermission("credit:loan:apply:approve")
    @Log(title = "用信人工审批", businessType = BusinessType.UPDATE)
    @PostMapping("/{loanApplyId}/approve")
    public R<CreditCommandReceiptVo> approve(@PathVariable Long loanApplyId,
                                             @Valid @RequestBody CreditGrantCommandBo bo) {
        return R.ok(loanAdminService.approve(loanApplyId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:loan:apply:disburse")
    @Log(title = "用信放款", businessType = BusinessType.UPDATE)
    @PostMapping("/{loanApplyId}/disburse")
    public R<Map<String, Object>> disburse(@PathVariable Long loanApplyId,
                                           @Valid @RequestBody CreditAdminCommandBo bo) {
        return R.ok(loanAdminService.disburse(loanApplyId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:loan:apply:approve")
    @Log(title = "用信风险结果手工恢复", businessType = BusinessType.UPDATE)
    @PostMapping("/{loanApplyId}/recover")
    public R<CreditCommandReceiptVo> recover(@PathVariable Long loanApplyId,
                                             @Valid @RequestBody CreditAdminCommandBo bo) {
        return R.ok(loanAdminService.recover(loanApplyId, bo, CreditAdminActor.current()));
    }
}
