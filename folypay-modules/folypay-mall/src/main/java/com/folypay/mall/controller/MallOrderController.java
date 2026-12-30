package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.bo.MallOrderBo;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.service.IMallOrderService;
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

/**
 * 订单 信息操作处理(后台)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/order")
public class MallOrderController extends BaseController {

    private final IMallOrderService orderService;
    private final com.folypay.mall.evidence.service.OrderEvidenceService orderEvidenceService;

    /**
     * 查询订单列表
     */
    @SaCheckPermission("mall:order:list")
    @GetMapping("/list")
    public R<PageResult<MallOrderVo>> list(MallOrderBo bo, PageQuery pageQuery) {
        return R.ok(orderService.queryPageList(bo, pageQuery));
    }

    /**
     * 获取订单详细信息
     *
     * @param orderId 主键
     */
    @SaCheckPermission("mall:order:query")
    @GetMapping("/{orderId}")
    public R<MallOrderVo> getInfo(@NotNull(message = "主键不能为空") @PathVariable Long orderId) {
        return R.ok(orderService.queryById(orderId));
    }

    /**
     * 订单影像证据分类目录，需独立影像查询权限并记录访问日志。
     *
     * @param orderId 主键
     */
    @cn.dev33.satoken.annotation.SaCheckLogin
    @GetMapping("/{orderId}/evidence-assets")
    public R<com.folypay.mall.evidence.domain.vo.OrderEvidenceCatalogVo> evidenceAssets(
        @NotNull(message = "主键不能为空") @PathVariable Long orderId) {
        return R.ok(orderEvidenceService.adminCatalog(orderId));
    }

    /**
     * 订单完成(客户已到店付款取货)
     *
     * @param orderId 主键
     */
    @SaCheckPermission("mall:order:complete")
    @Log(title = "订单完成", businessType = BusinessType.UPDATE)
    @PostMapping("/complete/{orderId}")
    public R<Void> complete(@NotNull(message = "主键不能为空") @PathVariable Long orderId) {
        return toAjax(orderService.complete(orderId));
    }

    /**
     * 分期订单交付(门店确认交付触发用信放款)
     *
     * @param orderId 主键
     */
    @SaCheckPermission("mall:order:complete")
    @Log(title = "分期订单交付", businessType = BusinessType.UPDATE)
    @PostMapping("/deliver/{orderId}")
    public R<Void> deliver(@NotNull(message = "主键不能为空") @PathVariable Long orderId) {
        return toAjax(orderService.deliver(orderId));
    }

    /**
     * 主动对账一笔放款处理中的分期订单
     *
     * @param orderId 主键
     */
    @SaCheckPermission("mall:order:complete")
    @Log(title = "分期用信对账", businessType = BusinessType.UPDATE)
    @PostMapping("/reconcile/{orderId}")
    public R<Void> reconcile(@NotNull(message = "主键不能为空") @PathVariable Long orderId) {
        return toAjax(orderService.reconcileLoan(orderId));
    }

    /**
     * 订单取消
     *
     * @param orderId 订单ID
     * @param reason  取消原因
     */
    @SaCheckPermission("mall:order:cancel")
    @Log(title = "订单取消", businessType = BusinessType.UPDATE)
    @PostMapping("/cancel/{orderId}")
    public R<Void> cancel(@NotNull(message = "主键不能为空") @PathVariable Long orderId,
                          @RequestParam(required = false) String reason) {
        return toAjax(orderService.cancel(orderId, reason));
    }

}
