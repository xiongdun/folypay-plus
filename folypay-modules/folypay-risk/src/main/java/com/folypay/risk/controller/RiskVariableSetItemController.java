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
import com.folypay.risk.domain.bo.RiskVariableSetItemBo;
import com.folypay.risk.domain.vo.RiskVariableSetItemVo;
import com.folypay.risk.service.IRiskVariableSetItemService;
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
 * 风险变量集固定版本明细管理接口。
 */
@Tag(name = "风险变量集明细管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/variable/set/item")
public class RiskVariableSetItemController extends BaseController {

    private final IRiskVariableSetItemService variableSetItemService;

    /** 分页查询变量集明细。 */
    @Operation(summary = "分页查询变量集明细")
    @SaCheckPermission("risk:variable:list")
    @GetMapping("/list")
    public R<PageResult<RiskVariableSetItemVo>> list(RiskVariableSetItemBo bo, PageQuery pageQuery) {
        return R.ok(variableSetItemService.queryPageList(bo, pageQuery));
    }

    /** 查询变量集明细详情。 */
    @Operation(summary = "查询变量集明细详情")
    @SaCheckPermission("risk:variable:query")
    @GetMapping("/{itemId}")
    public R<RiskVariableSetItemVo> getInfo(@NotNull(message = "变量集明细ID不能为空") @PathVariable Long itemId) {
        return R.ok(variableSetItemService.queryById(itemId));
    }

    /** 向草稿变量集添加固定变量版本。 */
    @Operation(summary = "新增变量集固定版本明细")
    @SaCheckPermission("risk:variable:add")
    @Log(title = "风险变量集明细", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<Void> add(@Validated(AddGroup.class) @RequestBody RiskVariableSetItemBo bo) {
        return toAjax(variableSetItemService.insertByBo(bo));
    }

    /** 修改草稿变量集明细。 */
    @Operation(summary = "修改变量集明细")
    @SaCheckPermission("risk:variable:edit")
    @Log(title = "风险变量集明细", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody RiskVariableSetItemBo bo) {
        return toAjax(variableSetItemService.updateByBo(bo));
    }

    /** 从草稿变量集移除明细。 */
    @Operation(summary = "删除变量集明细")
    @SaCheckPermission("risk:variable:remove")
    @Log(title = "风险变量集明细", businessType = BusinessType.DELETE)
    @DeleteMapping("/{itemIds}")
    public R<Void> remove(@NotEmpty(message = "变量集明细ID不能为空") @PathVariable Long[] itemIds) {
        return toAjax(variableSetItemService.deleteWithValidByIds(List.of(itemIds), true));
    }
}
