package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.bo.MallPromotionBo;
import com.folypay.mall.domain.vo.MallPromotionVo;
import com.folypay.mall.service.IMallPromotionService;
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
 * 促销活动 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/promotion")
public class MallPromotionController extends BaseController {

    private final IMallPromotionService promotionService;

    /**
     * 查询促销活动列表
     */
    @SaCheckPermission("mall:promotion:list")
    @GetMapping("/list")
    public R<PageResult<MallPromotionVo>> list(MallPromotionBo bo, PageQuery pageQuery) {
        return R.ok(promotionService.queryPageList(bo, pageQuery));
    }

    /**
     * 获取促销活动详细信息
     *
     * @param promotionId 主键
     */
    @SaCheckPermission("mall:promotion:query")
    @GetMapping("/{promotionId}")
    public R<MallPromotionVo> getInfo(@NotNull(message = "主键不能为空") @PathVariable Long promotionId) {
        return R.ok(promotionService.queryById(promotionId));
    }

    /**
     * 新增促销活动
     */
    @SaCheckPermission("mall:promotion:add")
    @Log(title = "促销活动", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated @RequestBody MallPromotionBo bo) {
        return toAjax(promotionService.insertByBo(bo));
    }

    /**
     * 修改促销活动
     */
    @SaCheckPermission("mall:promotion:edit")
    @Log(title = "促销活动", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated @RequestBody MallPromotionBo bo) {
        return toAjax(promotionService.updateByBo(bo));
    }

    /**
     * 删除促销活动
     *
     * @param promotionIds 主键串
     */
    @SaCheckPermission("mall:promotion:remove")
    @Log(title = "促销活动", businessType = BusinessType.DELETE)
    @DeleteMapping("/{promotionIds}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空") @PathVariable Long[] promotionIds) {
        return toAjax(promotionService.deleteWithValidByIds(List.of(promotionIds), true));
    }

}
