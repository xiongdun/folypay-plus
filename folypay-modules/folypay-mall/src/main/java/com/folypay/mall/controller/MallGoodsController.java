package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.bo.MallGoodsBo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import com.folypay.mall.service.IMallGoodsService;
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
 * 商品 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/goods")
public class MallGoodsController extends BaseController {

    private final IMallGoodsService goodsService;

    /**
     * 查询商品列表
     */
    @SaCheckPermission("mall:goods:list")
    @GetMapping("/list")
    public R<PageResult<MallGoodsVo>> list(MallGoodsBo bo, PageQuery pageQuery) {
        return R.ok(goodsService.queryPageList(bo, pageQuery));
    }

    /**
     * 获取商品详细信息
     *
     * @param goodsId 主键
     */
    @SaCheckPermission("mall:goods:query")
    @GetMapping("/{goodsId}")
    public R<MallGoodsVo> getInfo(@NotNull(message = "主键不能为空") @PathVariable Long goodsId) {
        return R.ok(goodsService.queryById(goodsId));
    }

    /**
     * 新增商品
     */
    @SaCheckPermission("mall:goods:add")
    @Log(title = "商品", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated @RequestBody MallGoodsBo bo) {
        return toAjax(goodsService.insertByBo(bo));
    }

    /**
     * 修改商品
     */
    @SaCheckPermission("mall:goods:edit")
    @Log(title = "商品", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated @RequestBody MallGoodsBo bo) {
        return toAjax(goodsService.updateByBo(bo));
    }

    /**
     * 删除商品
     *
     * @param goodsIds 主键串
     */
    @SaCheckPermission("mall:goods:remove")
    @Log(title = "商品", businessType = BusinessType.DELETE)
    @DeleteMapping("/{goodsIds}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空") @PathVariable Long[] goodsIds) {
        return toAjax(goodsService.deleteWithValidByIds(List.of(goodsIds), true));
    }

}
