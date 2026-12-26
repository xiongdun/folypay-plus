package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.vo.RiskDashboardDecisionVo;
import com.folypay.risk.domain.vo.RiskDashboardPendingVo;
import com.folypay.risk.service.RiskDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端首页风险只读统计接口。
 */
@Tag(name = "风险首页统计")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/dashboard")
public class RiskDashboardController extends BaseController {

    private final RiskDashboardService dashboardService;

    @Operation(summary = "查询风险决策结果分布与趋势")
    @SaCheckPermission("risk:decision:list")
    @GetMapping("/decision")
    public R<RiskDashboardDecisionVo> decision(@RequestParam(required = false) String month,
                                               @RequestParam(required = false) String beginDate,
                                               @RequestParam(required = false) String endDate) {
        return R.ok(dashboardService.decision(month, beginDate, endDate));
    }

    @Operation(summary = "查询人工复审待处理数量")
    @SaCheckPermission("risk:review:list")
    @GetMapping("/review")
    public R<RiskDashboardPendingVo> review() {
        return R.ok(dashboardService.reviewPending());
    }

    @Operation(summary = "查询风险预警待处理数量")
    @SaCheckPermission("risk:alert:list")
    @GetMapping("/alert")
    public R<RiskDashboardPendingVo> alert() {
        return R.ok(dashboardService.alertPending());
    }
}
