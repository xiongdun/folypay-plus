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
import com.folypay.risk.domain.bo.RiskVariableSetBo;
import com.folypay.risk.domain.vo.RiskVariableSetVo;
import com.folypay.risk.service.IRiskVariableSetService;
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
 * 风险变量集版本管理接口。
 */
@Tag(name = "风险变量集管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/variable/set")
public class RiskVariableSetController extends BaseController {

    private final IRiskVariableSetService variableSetService;

    /** 分页查询变量集版本。 */
    @Operation(summary = "分页查询变量集版本")
    @SaCheckPermission("risk:variable:list")
    @GetMapping("/list")
    public R<PageResult<RiskVariableSetVo>> list(RiskVariableSetBo bo, PageQuery pageQuery) {
        return R.ok(variableSetService.queryPageList(bo, pageQuery));
    }

    /** 查询变量集详情。 */
    @Operation(summary = "查询变量集详情")
    @SaCheckPermission("risk:variable:query")
    @GetMapping("/{variableSetId}")
    public R<RiskVariableSetVo> getInfo(@NotNull(message = "变量集ID不能为空") @PathVariable Long variableSetId) {
        return R.ok(variableSetService.queryById(variableSetId));
    }

    /** 新建变量集草稿版本。 */
    @Operation(summary = "新增变量集草稿版本")
    @SaCheckPermission("risk:variable:add")
    @Log(title = "风险变量集", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<Void> add(@Validated(AddGroup.class) @RequestBody RiskVariableSetBo bo) {
        return toAjax(variableSetService.insertByBo(bo));
    }

    /** 修改变量集草稿。 */
    @Operation(summary = "修改变量集草稿")
    @SaCheckPermission("risk:variable:edit")
    @Log(title = "风险变量集", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody RiskVariableSetBo bo) {
        return toAjax(variableSetService.updateByBo(bo));
    }

    /** 发布并冻结变量集版本清单和制品哈希。 */
    @Operation(summary = "发布并冻结变量集")
    @SaCheckPermission("risk:variable:publish")
    @Log(title = "风险变量集发布", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{variableSetId}/publish")
    public R<RiskVariableSetVo> publish(@NotNull(message = "变量集ID不能为空") @PathVariable Long variableSetId) {
        return R.ok(variableSetService.publish(variableSetId));
    }

    /** 删除草稿变量集，已发布版本由服务层阻止删除。 */
    @Operation(summary = "删除变量集草稿")
    @SaCheckPermission("risk:variable:remove")
    @Log(title = "风险变量集", businessType = BusinessType.DELETE)
    @DeleteMapping("/{variableSetIds}")
    public R<Void> remove(@NotEmpty(message = "变量集ID不能为空") @PathVariable Long[] variableSetIds) {
        return toAjax(variableSetService.deleteWithValidByIds(List.of(variableSetIds), true));
    }
}
