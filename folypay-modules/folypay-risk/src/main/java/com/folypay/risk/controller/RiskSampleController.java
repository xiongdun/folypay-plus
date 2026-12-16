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
import com.folypay.risk.domain.bo.RiskSampleBo;
import com.folypay.risk.domain.vo.RiskSampleVo;
import com.folypay.risk.service.IRiskSampleService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 风险样本观察点、观察期、表现期和失效管理接口。 */
@Tag(name = "风险样本管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/model/sample")
public class RiskSampleController extends BaseController {
    private final IRiskSampleService sampleService;

    /** 分页查询样本。 */
    @Operation(summary = "分页查询风险样本")
    @SaCheckPermission("risk:model:list")
    @GetMapping("/list")
    public R<PageResult<RiskSampleVo>> list(RiskSampleBo bo, PageQuery pageQuery) {
        return R.ok(sampleService.queryPageList(bo, pageQuery));
    }

    /** 查询样本及标签历史。 */
    @Operation(summary = "查询风险样本及标签历史")
    @SaCheckPermission("risk:model:query")
    @GetMapping("/{sampleId}")
    public R<RiskSampleVo> getInfo(@NotNull @PathVariable Long sampleId) {
        return R.ok(sampleService.queryById(sampleId));
    }

    /** 按已发布Y定义登记样本。 */
    @Operation(summary = "登记风险样本")
    @SaCheckPermission("risk:model:add")
    @Log(title = "风险样本", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskSampleVo> add(@Validated(AddGroup.class) @RequestBody RiskSampleBo bo) {
        return R.ok(sampleService.register(bo));
    }

    /** 修改样本备注。 */
    @Operation(summary = "修改风险样本备注")
    @SaCheckPermission("risk:model:edit")
    @Log(title = "风险样本", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody RiskSampleBo bo) {
        return toAjax(sampleService.updateByBo(bo));
    }

    /** 使样本失效并追加失效标签。 */
    @Operation(summary = "使风险样本及标签失效")
    @SaCheckPermission("risk:model:edit")
    @Log(title = "风险样本失效", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{sampleId}/invalidate")
    public R<RiskSampleVo> invalidate(@NotNull @PathVariable Long sampleId,
                                      @NotBlank @RequestParam String reason) {
        return R.ok(sampleService.invalidate(sampleId, reason));
    }

    /** 样本历史删除请求始终被服务层拒绝。 */
    @Operation(summary = "删除风险样本历史（服务层禁止删除）")
    @SaCheckPermission("risk:model:remove")
    @Log(title = "风险样本历史", businessType = BusinessType.DELETE)
    @DeleteMapping("/{sampleIds}")
    public R<Void> remove(@NotEmpty @PathVariable Long[] sampleIds) {
        return toAjax(sampleService.deleteWithValidByIds(List.of(sampleIds), true));
    }
}
