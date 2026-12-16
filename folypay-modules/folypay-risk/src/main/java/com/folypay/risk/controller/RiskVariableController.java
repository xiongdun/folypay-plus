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
import com.folypay.risk.domain.bo.RiskVariableBo;
import com.folypay.risk.domain.vo.RiskVariableVo;
import com.folypay.risk.service.IRiskVariableService;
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
 * 风险变量定义管理接口。
 */
@Tag(name = "风险变量定义管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/variable")
public class RiskVariableController extends BaseController {

    private final IRiskVariableService variableService;

    /** 分页查询变量定义。 */
    @Operation(summary = "分页查询变量定义")
    @SaCheckPermission("risk:variable:list")
    @GetMapping("/list")
    public R<PageResult<RiskVariableVo>> list(RiskVariableBo bo, PageQuery pageQuery) {
        return R.ok(variableService.queryPageList(bo, pageQuery));
    }

    /** 查询变量定义详情。 */
    @Operation(summary = "查询变量定义详情")
    @SaCheckPermission("risk:variable:query")
    @GetMapping("/{variableId}")
    public R<RiskVariableVo> getInfo(@NotNull(message = "变量ID不能为空") @PathVariable Long variableId) {
        return R.ok(variableService.queryById(variableId));
    }

    /** 登记永久唯一变量编码。 */
    @Operation(summary = "新增变量定义")
    @SaCheckPermission("risk:variable:add")
    @Log(title = "风险变量定义", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<Void> add(@Validated(AddGroup.class) @RequestBody RiskVariableBo bo) {
        return toAjax(variableService.insertByBo(bo));
    }

    /** 修改变量定义，变量编码不可变更。 */
    @Operation(summary = "修改变量定义")
    @SaCheckPermission("risk:variable:edit")
    @Log(title = "风险变量定义", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody RiskVariableBo bo) {
        return toAjax(variableService.updateByBo(bo));
    }

    /** 请求删除变量；服务层始终阻止删除以避免编码复用。 */
    @Operation(summary = "删除变量定义（服务层禁止物理删除）")
    @SaCheckPermission("risk:variable:remove")
    @Log(title = "风险变量定义", businessType = BusinessType.DELETE)
    @DeleteMapping("/{variableIds}")
    public R<Void> remove(@NotEmpty(message = "变量ID不能为空") @PathVariable Long[] variableIds) {
        return toAjax(variableService.deleteWithValidByIds(List.of(variableIds), true));
    }
}
