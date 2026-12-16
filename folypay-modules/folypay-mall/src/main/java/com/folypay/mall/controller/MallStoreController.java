package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.bo.MallStoreBo;
import com.folypay.mall.domain.vo.MallStoreVo;
import com.folypay.mall.service.IMallStoreService;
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
 * 门店 信息操作处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/store")
public class MallStoreController extends BaseController {

    private final IMallStoreService storeService;

    /**
     * 查询门店列表
     */
    @SaCheckPermission("mall:store:list")
    @GetMapping("/list")
    public R<List<MallStoreVo>> list(MallStoreBo bo) {
        return R.ok(storeService.queryList(bo));
    }

    /**
     * 获取门店详细信息
     *
     * @param storeId 主键
     */
    @SaCheckPermission("mall:store:query")
    @GetMapping("/{storeId}")
    public R<MallStoreVo> getInfo(@NotNull(message = "主键不能为空") @PathVariable Long storeId) {
        return R.ok(storeService.queryById(storeId));
    }

    /**
     * 新增门店
     */
    @SaCheckPermission("mall:store:add")
    @Log(title = "门店", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping()
    public R<Void> add(@Validated @RequestBody MallStoreBo bo) {
        return toAjax(storeService.insertByBo(bo));
    }

    /**
     * 修改门店
     */
    @SaCheckPermission("mall:store:edit")
    @Log(title = "门店", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping()
    public R<Void> edit(@Validated @RequestBody MallStoreBo bo) {
        return toAjax(storeService.updateByBo(bo));
    }

    /**
     * 删除门店
     *
     * @param storeIds 主键串
     */
    @SaCheckPermission("mall:store:remove")
    @Log(title = "门店", businessType = BusinessType.DELETE)
    @DeleteMapping("/{storeIds}")
    public R<Void> remove(@NotEmpty(message = "主键不能为空") @PathVariable Long[] storeIds) {
        return toAjax(storeService.deleteWithValidByIds(List.of(storeIds), true));
    }

}
