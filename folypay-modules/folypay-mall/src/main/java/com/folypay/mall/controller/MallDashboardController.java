package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.vo.MallDashboardOrderVo;
import com.folypay.mall.service.MallDashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端首页商城只读统计接口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/dashboard")
public class MallDashboardController extends BaseController {

    private final MallDashboardService dashboardService;

    @SaCheckPermission("mall:order:list")
    @GetMapping("/order")
    public R<MallDashboardOrderVo> order(@RequestParam(required = false) String month,
                                         @RequestParam(required = false) String beginDate,
                                         @RequestParam(required = false) String endDate) {
        return R.ok(dashboardService.order(month, beginDate, endDate));
    }
}
