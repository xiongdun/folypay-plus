package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.service.IAppOrderService;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 对客订单接口(需登录;客户身份取自登录上下文,不接受页面传入的客户ID)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/app/order")
public class AppOrderController extends BaseController {

    private final IAppOrderService appOrderService;

    /**
     * 创建到店付款的订单
     */
    @SaCheckLogin
    @Log(title = "商城下单", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Map<String, Long>> create(@Validated @RequestBody AppOrderCreateBo bo) {
        return R.ok(Map.of("orderId", appOrderService.create(bo)));
    }

    /**
     * 我的订单
     *
     * @param status 订单状态筛选,可为空
     */
    @SaCheckLogin
    @GetMapping("/list")
    public R<PageResult<MallOrderVo>> list(@RequestParam(required = false) String status, PageQuery pageQuery) {
        return R.ok(appOrderService.queryMyPage(status, pageQuery));
    }

    /**
     * 我的订单详情
     *
     * @param orderId 订单ID
     */
    @SaCheckLogin
    @GetMapping("/{orderId}")
    public R<MallOrderVo> detail(@NotNull(message = "主键不能为空") @PathVariable Long orderId) {
        return R.ok(appOrderService.queryMyById(orderId));
    }

    /**
     * 取消我的待付款订单
     *
     * @param orderId 订单ID
     */
    @SaCheckLogin
    @Log(title = "商城取消订单", businessType = BusinessType.UPDATE)
    @PostMapping("/cancel/{orderId}")
    public R<Void> cancel(@NotNull(message = "主键不能为空") @PathVariable Long orderId) {
        return toAjax(appOrderService.cancel(orderId));
    }

}
