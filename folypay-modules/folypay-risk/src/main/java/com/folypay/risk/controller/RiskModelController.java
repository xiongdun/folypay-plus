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
import com.folypay.risk.domain.bo.RiskModelBo;
import com.folypay.risk.domain.vo.RiskModelVo;
import com.folypay.risk.service.IRiskModelService;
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

/** 风险模型主档管理接口。 */
@Tag(name = "风险模型主档管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/model")
public class RiskModelController extends BaseController {
    private final IRiskModelService modelService;

    /** 分页查询模型。 */
    @Operation(summary = "分页查询模型")
    @SaCheckPermission("risk:model:list")
    @GetMapping("/list")
    public R<PageResult<RiskModelVo>> list(RiskModelBo bo, PageQuery pageQuery) {
        return R.ok(modelService.queryPageList(bo, pageQuery));
    }

    /** 查询模型详情。 */
    @Operation(summary = "查询模型详情")
    @SaCheckPermission("risk:model:query")
    @GetMapping("/{modelId}")
    public R<RiskModelVo> getInfo(@NotNull @PathVariable Long modelId) {
        return R.ok(modelService.queryById(modelId));
    }

    /** 登记模型主档。 */
    @Operation(summary = "登记模型主档")
    @SaCheckPermission("risk:model:add")
    @Log(title = "风险模型主档", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskModelVo> add(@Validated(AddGroup.class) @RequestBody RiskModelBo bo) {
        return R.ok(modelService.register(bo));
    }

    /** 修改草稿模型主档。 */
    @Operation(summary = "修改草稿模型主档")
    @SaCheckPermission("risk:model:edit")
    @Log(title = "风险模型主档", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated({AddGroup.class, EditGroup.class}) @RequestBody RiskModelBo bo) {
        return toAjax(modelService.updateByBo(bo));
    }

    /** 删除无版本的草稿主档。 */
    @Operation(summary = "删除无版本的草稿模型")
    @SaCheckPermission("risk:model:remove")
    @Log(title = "风险模型主档", businessType = BusinessType.DELETE)
    @DeleteMapping("/{modelIds}")
    public R<Void> remove(@NotEmpty @PathVariable Long[] modelIds) {
        return toAjax(modelService.deleteWithValidByIds(List.of(modelIds), true));
    }
}
