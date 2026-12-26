package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskSampleLabelBo;
import com.folypay.risk.domain.vo.RiskSampleLabelVo;
import com.folypay.risk.service.IRiskSampleLabelService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/** 风险样本标签追加、查询和成熟管理接口。 */
@Tag(name = "风险样本标签管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/model/sample/label")
public class RiskSampleLabelController extends BaseController {
    private final IRiskSampleLabelService sampleLabelService;

    /** 分页查询标签。 */
    @Operation(summary = "分页查询样本标签")
    @SaCheckPermission(value = {"risk:model:list", "risk:sample:list"}, mode = SaMode.OR)
    @GetMapping("/list")
    public R<PageResult<RiskSampleLabelVo>> list(RiskSampleLabelBo bo, PageQuery pageQuery) {
        return R.ok(sampleLabelService.queryPageList(bo, pageQuery));
    }

    /** 查询样本标签历史。 */
    @Operation(summary = "查询样本标签版本历史")
    @SaCheckPermission(value = {"risk:model:query", "risk:sample:query"}, mode = SaMode.OR)
    @GetMapping("/history/{sampleId}")
    public R<List<RiskSampleLabelVo>> history(@NotNull @PathVariable Long sampleId) {
        return R.ok(sampleLabelService.queryBySampleId(sampleId));
    }

    /** 查询标签详情。 */
    @Operation(summary = "查询样本标签详情")
    @SaCheckPermission(value = {"risk:model:query", "risk:sample:query"}, mode = SaMode.OR)
    @GetMapping("/{labelId}")
    public R<RiskSampleLabelVo> getInfo(@NotNull @PathVariable Long labelId) {
        return R.ok(sampleLabelService.queryById(labelId));
    }

    /** 追加标签修正版本。 */
    @Operation(summary = "追加样本标签修正版本")
    @SaCheckPermission(value = {"risk:model:add", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险样本标签", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskSampleLabelVo> add(@Validated(AddGroup.class) @RequestBody RiskSampleLabelBo bo) {
        return R.ok(sampleLabelService.append(bo));
    }

    /** 执行当前时点的到期标签成熟。 */
    @Operation(summary = "执行到期样本标签成熟")
    @SaCheckPermission(value = {"risk:model:edit", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险样本标签成熟", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/mature")
    public R<Integer> mature() {
        return R.ok(sampleLabelService.matureDue(LocalDateTime.now()));
    }

    /** 标签历史删除请求始终被服务层拒绝。 */
    @Operation(summary = "删除样本标签历史（服务层禁止删除）")
    @SaCheckPermission(value = {"risk:model:remove", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险样本标签历史", businessType = BusinessType.DELETE)
    @DeleteMapping("/{labelIds}")
    public R<Void> remove(@NotEmpty @PathVariable Long[] labelIds) {
        return toAjax(sampleLabelService.deleteWithValidByIds(List.of(labelIds), true));
    }
}
