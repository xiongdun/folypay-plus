package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.bo.MallCategoryBo;
import com.folypay.mall.domain.vo.MallCategoryVo;
import com.folypay.mall.service.IMallCategoryService;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商品分类 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/category")
public class MallCategoryController extends BaseController {

    private final IMallCategoryService categoryService;

    /**
     * 查询商品分类列表
     */
    @SaCheckPermission("mall:category:list")
    @GetMapping("/list")
    public R<List<MallCategoryVo>> list(MallCategoryBo bo) {
        return R.ok(categoryService.queryList(bo));
    }

    /**
     * 获取商品分类详细信息
     *
     * @param categoryId 主键
     */
    @SaCheckPermission("mall:category:query")
    @GetMapping("/{categoryId}")
    public R<MallCategoryVo> getInfo(@NotNull(message = "主键不能为空") @PathVariable Long categoryId) {
        return R.ok(categoryService.queryById(categoryId));
    }

    /**
     * 新增商品分类
     */
    @SaCheckPermission("mall:category:add")
    @Log(title = "商品分类", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated @RequestBody MallCategoryBo bo) {
        return toAjax(categoryService.insertByBo(bo));
    }

    /**
     * 修改商品分类
     */
    @SaCheckPermission("mall:category:edit")
    @Log(title = "商品分类", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated @RequestBody MallCategoryBo bo) {
        return toAjax(categoryService.updateByBo(bo));
    }

    /**
     * 删除商品分类
     *
     * @param categoryIds 主键串
     */
    @SaCheckPermission("mall:category:remove")
    @Log(title = "商品分类", businessType = BusinessType.DELETE)
    @DeleteMapping("/{categoryIds}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空") @PathVariable Long[] categoryIds) {
        return toAjax(categoryService.deleteWithValidByIds(List.of(categoryIds), true));
    }

}
