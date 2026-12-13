package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.bo.MallBannerBo;
import com.folypay.mall.domain.vo.MallBannerVo;
import com.folypay.mall.service.IMallBannerService;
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
 * 轮播图 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/banner")
public class MallBannerController extends BaseController {

    private final IMallBannerService bannerService;

    /**
     * 查询轮播图列表
     */
    @SaCheckPermission("mall:banner:list")
    @GetMapping("/list")
    public R<PageResult<MallBannerVo>> list(MallBannerBo bo, PageQuery pageQuery) {
        return R.ok(bannerService.queryPageList(bo, pageQuery));
    }

    /**
     * 获取轮播图详细信息
     *
     * @param bannerId 主键
     */
    @SaCheckPermission("mall:banner:query")
    @GetMapping("/{bannerId}")
    public R<MallBannerVo> getInfo(@NotNull(message = "主键不能为空") @PathVariable Long bannerId) {
        return R.ok(bannerService.queryById(bannerId));
    }

    /**
     * 新增轮播图
     */
    @SaCheckPermission("mall:banner:add")
    @Log(title = "轮播图", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated @RequestBody MallBannerBo bo) {
        return toAjax(bannerService.insertByBo(bo));
    }

    /**
     * 修改轮播图
     */
    @SaCheckPermission("mall:banner:edit")
    @Log(title = "轮播图", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated @RequestBody MallBannerBo bo) {
        return toAjax(bannerService.updateByBo(bo));
    }

    /**
     * 删除轮播图
     *
     * @param bannerIds 主键串
     */
    @SaCheckPermission("mall:banner:remove")
    @Log(title = "轮播图", businessType = BusinessType.DELETE)
    @DeleteMapping("/{bannerIds}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空") @PathVariable Long[] bannerIds) {
        return toAjax(bannerService.deleteWithValidByIds(List.of(bannerIds), true));
    }

}
