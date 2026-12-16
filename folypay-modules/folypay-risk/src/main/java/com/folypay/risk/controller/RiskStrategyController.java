package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskStrategyBo;
import com.folypay.risk.domain.vo.RiskStrategyVo;
import com.folypay.risk.service.IRiskStrategyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
 * 风险策略主档管理接口。
 */
@Tag(name = "风险策略主档管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/strategy")
public class RiskStrategyController extends BaseController {

    private final IRiskStrategyService strategyService;

    /** 分页查询策略主档。 */
    @Operation(summary = "分页查询策略主档")
    @SaCheckPermission("risk:strategy:list")
    @GetMapping("/list")
    public R<PageResult<RiskStrategyVo>> list(RiskStrategyBo bo, PageQuery pageQuery) {
        return R.ok(strategyService.queryPageList(bo, pageQuery));
    }

    /** 查询策略主档详情。 */
    @Operation(summary = "查询策略主档详情")
    @SaCheckPermission("risk:strategy:query")
    @GetMapping("/{strategyId}")
    public R<RiskStrategyVo> getInfo(@NotNull(message = "策略ID不能为空") @PathVariable Long strategyId) {
        return R.ok(strategyService.queryById(strategyId));
    }

    /** 新增策略主档。 */
    @Operation(summary = "新增策略主档")
    @SaCheckPermission("risk:strategy:add")
    @Log(title = "风险策略主档", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<Void> add(@Validated(AddGroup.class) @RequestBody RiskStrategyBo bo) {
        return toAjax(strategyService.insertByBo(bo));
    }

    /** 修改策略主档。 */
    @Operation(summary = "修改策略主档")
    @SaCheckPermission("risk:strategy:edit")
    @Log(title = "风险策略主档", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody RiskStrategyBo bo) {
        return toAjax(strategyService.updateByBo(bo));
    }

    /** 删除无历史版本的策略主档。 */
    @Operation(summary = "删除无历史版本的策略主档")
    @SaCheckPermission("risk:strategy:remove")
    @Log(title = "风险策略主档", businessType = BusinessType.DELETE)
    @DeleteMapping("/{strategyIds}")
    public R<Void> remove(@NotEmpty(message = "策略ID不能为空") @PathVariable Long[] strategyIds) {
        return toAjax(strategyService.deleteWithValidByIds(List.of(strategyIds), true));
    }
}
