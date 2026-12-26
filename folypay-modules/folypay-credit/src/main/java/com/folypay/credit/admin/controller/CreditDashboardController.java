package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.domain.vo.CreditDashboardLoanVo;
import com.folypay.credit.admin.domain.vo.CreditDashboardPendingVo;
import com.folypay.credit.admin.service.CreditDashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端首页只读统计接口，权限与各业务列表保持一致。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/dashboard")
public class CreditDashboardController extends BaseController {

    private final CreditDashboardService dashboardService;

    @SaCheckPermission("credit:loan:apply:list")
    @GetMapping("/loan")
    public R<CreditDashboardLoanVo> loan(@RequestParam(required = false) String month,
                                         @RequestParam(required = false) String beginDate,
                                         @RequestParam(required = false) String endDate) {
        return R.ok(dashboardService.loan(month, beginDate, endDate));
    }

    @SaCheckPermission("credit:intake:list")
    @GetMapping("/intake")
    public R<CreditDashboardPendingVo> intake() {
        return R.ok(dashboardService.intakePending());
    }

    @SaCheckPermission("credit:grant:apply:list")
    @GetMapping("/grant")
    public R<CreditDashboardPendingVo> grant() {
        return R.ok(dashboardService.grantPending());
    }

    @SaCheckPermission("credit:collection:list")
    @GetMapping("/collection")
    public R<CreditDashboardPendingVo> collection() {
        return R.ok(dashboardService.collectionPending());
    }
}
