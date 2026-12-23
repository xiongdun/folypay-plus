package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.service.CreditProductAdminService;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.domain.bo.CreditProductBo;
import com.folypay.credit.domain.vo.CreditProductVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 信贷管理端产品运营接口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/product")
public class CreditProductAdminController extends BaseController {

    private final CreditProductAdminService productAdminService;

    @SaCheckPermission("credit:product:list")
    @GetMapping("/list")
    public R<PageResult<CreditProductVo>> list(CreditProductBo bo, PageQuery pageQuery) {
        return R.ok(productAdminService.page(bo, pageQuery));
    }

    @SaCheckPermission("credit:product:query")
    @GetMapping("/{productId}")
    public R<CreditProductVo> detail(@PathVariable Long productId) {
        return R.ok(productAdminService.detail(productId));
    }

    @SaCheckPermission("credit:product:add")
    @Log(title = "信贷产品新增", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> create(@Valid @RequestBody CreditProductBo bo) {
        productAdminService.create(bo);
        return R.ok();
    }

    @SaCheckPermission("credit:product:edit")
    @Log(title = "信贷产品编辑", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> update(@Valid @RequestBody CreditProductBo bo) {
        productAdminService.update(bo);
        return R.ok();
    }

    @SaCheckPermission("credit:product:edit")
    @Log(title = "信贷产品上架", businessType = BusinessType.UPDATE)
    @PostMapping("/{productId}/on-shelf")
    public R<CreditCommandReceiptVo> onShelf(@PathVariable Long productId,
                                             @Valid @RequestBody CreditAdminCommandBo bo) {
        return R.ok(productAdminService.onShelf(productId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:product:edit")
    @Log(title = "信贷产品下架", businessType = BusinessType.UPDATE)
    @PostMapping("/{productId}/off-shelf")
    public R<CreditCommandReceiptVo> offShelf(@PathVariable Long productId,
                                              @Valid @RequestBody CreditAdminCommandBo bo) {
        return R.ok(productAdminService.offShelf(productId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:product:archive")
    @Log(title = "信贷产品归档", businessType = BusinessType.UPDATE)
    @PostMapping("/{productId}/archive")
    public R<CreditCommandReceiptVo> archive(@PathVariable Long productId,
                                             @Valid @RequestBody CreditAdminCommandBo bo) {
        return R.ok(productAdminService.archive(productId, bo, CreditAdminActor.current()));
    }
}
