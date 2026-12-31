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
import com.folypay.risk.domain.bo.RiskVariableVersionBo;
import com.folypay.risk.domain.bo.RiskVariableRetireBo;
import com.folypay.risk.domain.vo.RiskVariableVersionVo;
import com.folypay.risk.service.IRiskVariableVersionService;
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
 * 风险变量计算口径版本管理接口。
 */
@Tag(name = "风险变量版本管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/variable/version")
public class RiskVariableVersionController extends BaseController {

    private final IRiskVariableVersionService variableVersionService;

    /** 分页查询变量版本。 */
    @Operation(summary = "分页查询变量版本")
    @SaCheckPermission("risk:variable:list")
    @GetMapping("/list")
    public R<PageResult<RiskVariableVersionVo>> list(RiskVariableVersionBo bo, PageQuery pageQuery) {
        return R.ok(variableVersionService.queryPageList(bo, pageQuery));
    }

    /** 查询变量全部历史版本。 */
    @Operation(summary = "查询变量全部历史版本")
    @SaCheckPermission("risk:variable:query")
    @GetMapping("/history/{variableId}")
    public R<List<RiskVariableVersionVo>> history(@NotNull(message = "变量ID不能为空") @PathVariable Long variableId) {
        return R.ok(variableVersionService.queryByVariableId(variableId));
    }

    /** 查询变量版本详情。 */
    @Operation(summary = "查询变量版本详情")
    @SaCheckPermission("risk:variable:query")
    @GetMapping("/{variableVersionId}")
    public R<RiskVariableVersionVo> getInfo(
        @NotNull(message = "变量版本ID不能为空") @PathVariable Long variableVersionId) {
        return R.ok(variableVersionService.queryById(variableVersionId));
    }

    /** 创建独立计算口径版本。 */
    @Operation(summary = "创建变量计算口径版本")
    @SaCheckPermission("risk:variable:add")
    @Log(title = "风险变量版本", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskVariableVersionVo> add(@Validated(AddGroup.class) @RequestBody RiskVariableVersionBo bo) {
        return R.ok(variableVersionService.createNewVersion(bo));
    }

    /** 修改草稿的非口径信息。 */
    @Operation(summary = "修改变量版本草稿")
    @SaCheckPermission("risk:variable:edit")
    @Log(title = "风险变量版本", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody RiskVariableVersionBo bo) {
        return toAjax(variableVersionService.updateByBo(bo));
    }

    /** 依赖检查通过后发布变量版本。 */
    @Operation(summary = "发布变量版本")
    @SaCheckPermission("risk:variable:publish")
    @Log(title = "风险变量版本发布", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{variableVersionId}/publish")
    public R<RiskVariableVersionVo> publish(
        @NotNull(message = "变量版本ID不能为空") @PathVariable Long variableVersionId) {
        return R.ok(variableVersionService.publish(variableVersionId));
    }

    /** 退役已发布变量版本，后续决策引用将按未发布门禁失败。 */
    @Operation(summary = "退役变量版本")
    @SaCheckPermission("risk:variable:edit")
    @Log(title = "风险变量版本退役", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{variableVersionId}/retire")
    public R<RiskVariableVersionVo> retire(
        @NotNull(message = "变量版本ID不能为空") @PathVariable Long variableVersionId,
        @Validated @RequestBody RiskVariableRetireBo bo) {
        return R.ok(variableVersionService.retire(variableVersionId, bo.getReason()));
    }

    /** 请求删除历史版本；服务层始终阻止删除。 */
    @Operation(summary = "删除变量历史版本（服务层禁止删除）")
    @SaCheckPermission("risk:variable:remove")
    @Log(title = "风险变量历史版本", businessType = BusinessType.DELETE)
    @DeleteMapping("/{variableVersionIds}")
    public R<Void> remove(@NotEmpty(message = "变量版本ID不能为空") @PathVariable Long[] variableVersionIds) {
        return toAjax(variableVersionService.deleteWithValidByIds(List.of(variableVersionIds), true));
    }
}
