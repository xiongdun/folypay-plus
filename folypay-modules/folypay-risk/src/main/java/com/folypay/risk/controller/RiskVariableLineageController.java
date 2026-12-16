package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskVariableLineageBo;
import com.folypay.risk.domain.vo.RiskVariableImpactVo;
import com.folypay.risk.domain.vo.RiskVariableLineageVo;
import com.folypay.risk.service.IRiskVariableLineageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 风险变量血缘与影响分析接口。
 */
@Tag(name = "风险变量血缘管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/variable/lineage")
public class RiskVariableLineageController extends BaseController {

    private final IRiskVariableLineageService variableLineageService;

    /** 分页查询变量血缘。 */
    @Operation(summary = "分页查询变量血缘")
    @SaCheckPermission("risk:variable:list")
    @GetMapping("/list")
    public R<PageResult<RiskVariableLineageVo>> list(RiskVariableLineageBo bo, PageQuery pageQuery) {
        return R.ok(variableLineageService.queryPageList(bo, pageQuery));
    }

    /** 查询血缘详情。 */
    @Operation(summary = "查询变量血缘详情")
    @SaCheckPermission("risk:variable:query")
    @GetMapping("/{lineageId}")
    public R<RiskVariableLineageVo> getInfo(@NotNull(message = "血缘ID不能为空") @PathVariable Long lineageId) {
        return R.ok(variableLineageService.queryById(lineageId));
    }

    /** 查询变量的传递下游影响。 */
    @Operation(summary = "查询变量下游影响")
    @SaCheckPermission("risk:variable:query")
    @GetMapping("/impact/{variableCode}")
    public R<RiskVariableImpactVo> impact(
        @NotBlank(message = "变量编码不能为空") @PathVariable String variableCode) {
        return R.ok(variableLineageService.queryDownstreamImpact(variableCode));
    }

    /** 追加血缘并校验循环依赖。 */
    @Operation(summary = "新增变量血缘")
    @SaCheckPermission("risk:variable:add")
    @Log(title = "风险变量血缘", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<Void> add(@Validated(AddGroup.class) @RequestBody RiskVariableLineageBo bo) {
        return toAjax(variableLineageService.insertByBo(bo));
    }

    /** 请求删除血缘；服务层阻止修改历史血缘。 */
    @Operation(summary = "删除变量血缘（服务层禁止删除历史血缘）")
    @SaCheckPermission("risk:variable:remove")
    @Log(title = "风险变量血缘", businessType = BusinessType.DELETE)
    @DeleteMapping("/{lineageIds}")
    public R<Void> remove(@NotEmpty(message = "血缘ID不能为空") @PathVariable Long[] lineageIds) {
        return toAjax(variableLineageService.deleteWithValidByIds(List.of(lineageIds), true));
    }
}
