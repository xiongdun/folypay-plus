package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.excel.utils.ExcelBuilder;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.domain.bo.CreditProductBo;
import com.folypay.credit.domain.vo.CreditProductVo;
import com.folypay.credit.service.ICreditProductService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * 信贷产品配置 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/product")
public class CreditProductController extends BaseController {

    private final ICreditProductService productService;

    /**
     * 获取产品列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:product:list")
    @GetMapping("/list")
    public R<PageResult<CreditProductVo>> list(CreditProductBo bo, PageQuery pageQuery) {
        return R.ok(productService.selectPageProductList(bo, pageQuery));
    }

    /**
     * 导出产品列表
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Log(title = "信贷产品", businessType = BusinessType.EXPORT)
    @SaCheckPermission("credit:product:export")
    @PostMapping("/export")
    public void export(CreditProductBo bo, HttpServletResponse response) {
        List<CreditProductVo> list = productService.selectProductList(bo);
        ExcelBuilder.of(list, CreditProductVo.class).sheetName("信贷产品").toResponse(response);
    }

    /**
     * 根据产品ID获取详细信息
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:product:query")
    @GetMapping("/{productId}")
    public R<CreditProductVo> getInfo(@PathVariable Long productId) {
        return R.ok(productService.selectProductById(productId));
    }

    /**
     * 新增产品
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:product:add")
    @Log(title = "信贷产品", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody CreditProductBo bo) {
        productService.insertProduct(bo);
        return R.ok();
    }

    /**
     * 修改产品
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:product:edit")
    @Log(title = "信贷产品", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated @RequestBody CreditProductBo bo) {
        productService.updateProduct(bo);
        return R.ok();
    }

    /**
     * 产品上架
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:product:edit")
    @Log(title = "信贷产品", businessType = BusinessType.UPDATE)
    @PutMapping("/onShelf/{productId}")
    public R<Void> onShelf(@PathVariable Long productId) {
        productService.onShelf(productId);
        return R.ok();
    }

    /**
     * 产品下架
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:product:edit")
    @Log(title = "信贷产品", businessType = BusinessType.UPDATE)
    @PutMapping("/offShelf/{productId}")
    public R<Void> offShelf(@PathVariable Long productId) {
        productService.offShelf(productId);
        return R.ok();
    }

    /**
     * 删除产品
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @SaCheckPermission("credit:product:remove")
    @Log(title = "信贷产品", businessType = BusinessType.DELETE)
    @DeleteMapping("/{productIds}")
    public R<Void> remove(@PathVariable Long[] productIds) {
        productService.deleteProductByIds(Arrays.asList(productIds));
        return R.ok();
    }

}
