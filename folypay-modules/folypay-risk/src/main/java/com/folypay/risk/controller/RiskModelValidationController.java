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
import com.folypay.risk.domain.bo.RiskModelValidationBo;
import com.folypay.risk.domain.vo.RiskModelValidationVo;
import com.folypay.risk.service.IRiskModelValidationService;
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

/** 风险模型独立验证记录管理接口。 */
@Tag(name = "风险模型独立验证管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/model/validation")
public class RiskModelValidationController extends BaseController {
    private final IRiskModelValidationService validationService;

    /** 分页查询验证记录。 */
    @Operation(summary = "分页查询模型验证记录")
    @SaCheckPermission("risk:model:list")
    @GetMapping("/list")
    public R<PageResult<RiskModelValidationVo>> list(RiskModelValidationBo bo, PageQuery pageQuery) {
        return R.ok(validationService.queryPageList(bo, pageQuery));
    }

    /** 查询版本验证历史。 */
    @Operation(summary = "查询模型版本验证历史")
    @SaCheckPermission("risk:model:query")
    @GetMapping("/history/{modelVersionId}")
    public R<List<RiskModelValidationVo>> history(@NotNull @PathVariable Long modelVersionId) {
        return R.ok(validationService.queryByVersionId(modelVersionId));
    }

    /** 查询验证详情。 */
    @Operation(summary = "查询模型验证详情")
    @SaCheckPermission("risk:model:query")
    @GetMapping("/{validationId}")
    public R<RiskModelValidationVo> getInfo(@NotNull @PathVariable Long validationId) {
        return R.ok(validationService.queryById(validationId));
    }

    /** 追加独立验证记录。 */
    @Operation(summary = "追加模型独立验证记录")
    @SaCheckPermission("risk:model:add")
    @Log(title = "风险模型独立验证", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskModelValidationVo> add(@Validated(AddGroup.class) @RequestBody RiskModelValidationBo bo) {
        return R.ok(validationService.insertByBo(bo));
    }

    /** 补充尚未完成的验证记录。 */
    @Operation(summary = "补充未完成的模型验证记录")
    @SaCheckPermission("risk:model:edit")
    @Log(title = "风险模型独立验证", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated({AddGroup.class, EditGroup.class}) @RequestBody RiskModelValidationBo bo) {
        return toAjax(validationService.updateByBo(bo));
    }

    /** 验证历史删除请求始终被服务层拒绝。 */
    @Operation(summary = "删除模型验证历史（服务层禁止删除）")
    @SaCheckPermission("risk:model:remove")
    @Log(title = "风险模型验证历史", businessType = BusinessType.DELETE)
    @DeleteMapping("/{validationIds}")
    public R<Void> remove(@NotEmpty @PathVariable Long[] validationIds) {
        return toAjax(validationService.deleteWithValidByIds(List.of(validationIds), true));
    }
}
