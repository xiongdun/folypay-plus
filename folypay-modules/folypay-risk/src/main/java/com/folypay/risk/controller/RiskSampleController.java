package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RejectInferenceBo;
import com.folypay.risk.domain.bo.RejectReleaseBo;
import com.folypay.risk.domain.bo.RiskSampleBo;
import com.folypay.risk.domain.vo.RiskSampleVo;
import com.folypay.risk.service.IRiskSampleService;
import com.folypay.risk.service.RejectInferenceConfig;
import com.folypay.risk.service.RejectInferenceReport;
import com.folypay.risk.service.RejectInferenceResult;
import com.folypay.risk.service.RejectInferenceService;
import com.folypay.risk.service.RejectReleaseResult;
import com.folypay.risk.service.RejectSamplingReleaseService;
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
    private final RejectSamplingReleaseService rejectSamplingReleaseService;
    private final RejectInferenceService rejectInferenceService;

    /** 分页查询样本。 */
    @Operation(summary = "分页查询风险样本")
    @SaCheckPermission(value = {"risk:model:list", "risk:sample:list"}, mode = SaMode.OR)
    @GetMapping("/list")
    public R<PageResult<RiskSampleVo>> list(RiskSampleBo bo, PageQuery pageQuery) {
        return R.ok(sampleService.queryPageList(bo, pageQuery));
    }

    /** 查询样本及标签历史。 */
    @Operation(summary = "查询风险样本及标签历史")
    @SaCheckPermission(value = {"risk:model:query", "risk:sample:query"}, mode = SaMode.OR)
    @GetMapping("/{sampleId}")
    public R<RiskSampleVo> getInfo(@NotNull @PathVariable Long sampleId) {
        return R.ok(sampleService.queryById(sampleId));
    }

    /** 按已发布Y定义登记样本。 */
    @Operation(summary = "登记风险样本")
    @SaCheckPermission(value = {"risk:model:add", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险样本", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskSampleVo> add(@Validated(AddGroup.class) @RequestBody RiskSampleBo bo) {
        return R.ok(sampleService.register(bo));
    }

    /** 修改样本备注。 */
    @Operation(summary = "修改风险样本备注")
    @SaCheckPermission(value = {"risk:model:edit", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险样本", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody RiskSampleBo bo) {
        return toAjax(sampleService.updateByBo(bo));
    }

    /** 使样本失效并追加失效标签。 */
    @Operation(summary = "使风险样本及标签失效")
    @SaCheckPermission(value = {"risk:model:edit", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险样本失效", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{sampleId}/invalidate")
    public R<RiskSampleVo> invalidate(@NotNull @PathVariable Long sampleId,
                                      @NotBlank @RequestParam String reason) {
        return R.ok(sampleService.invalidate(sampleId, reason));
    }

    /** 样本历史删除请求始终被服务层拒绝。 */
    @Operation(summary = "删除风险样本历史（服务层禁止删除）")
    @SaCheckPermission(value = {"risk:model:remove", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "风险样本历史", businessType = BusinessType.DELETE)
    @DeleteMapping("/{sampleIds}")
    public R<Void> remove(@NotEmpty @PathVariable Long[] sampleIds) {
        return toAjax(sampleService.deleteWithValidByIds(List.of(sampleIds), true));
    }

    /** 按批准比例或白名单对拒绝申请抽样放行或进入低额挑战流程。 */
    @Operation(summary = "抽样放行或低额挑战拒绝申请")
    @SaCheckPermission(value = {"risk:model:add", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "拒绝样本抽样放行", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/reject-release")
    public R<RejectReleaseResult> rejectRelease(@RequestBody RejectReleaseBo bo) {
        return R.ok(rejectSamplingReleaseService.release(bo));
    }

    /** 对拒绝样本执行独立拒绝推断并记录方法、口径与权重版本。 */
    @Operation(summary = "执行拒绝推断")
    @SaCheckPermission(value = {"risk:model:edit", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "拒绝推断", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{sampleId}/reject-inference")
    public R<RejectInferenceResult> rejectInference(@NotNull @PathVariable Long sampleId,
                                                     @RequestBody RejectInferenceBo bo) {
        return R.ok(rejectInferenceService.infer(sampleId, new RejectInferenceConfig(bo.getMethod(),
            bo.getWeightVersion(), bo.getSamplingRate(), bo.getInferredBadRate(), bo.getInverseMillsLambda())));
    }

    /** 生成区分观测样本与推断样本效果的拒绝推断报告。 */
    @Operation(summary = "查询拒绝推断观测与推断样本效果报告")
    @SaCheckPermission(value = {"risk:model:query", "risk:sample:query"}, mode = SaMode.OR)
    @Log(title = "拒绝推断报告", businessType = BusinessType.OTHER)
    @PostMapping("/reject-inference/report")
    public R<RejectInferenceReport> rejectInferenceReport(@RequestBody RejectInferenceBo bo) {
        return R.ok(rejectInferenceService.report(bo.getSampleIds()));
    }

    /** 将拒绝推断方法、参数、权重版本与报告冻结到模型版本训练范围。 */
    @Operation(summary = "冻结拒绝推断口径至模型版本")
    @SaCheckPermission(value = {"risk:model:edit", "risk:sample:label"}, mode = SaMode.OR)
    @Log(title = "冻结拒绝推断口径", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/reject-inference/freeze/{modelVersionId}")
    public R<RejectInferenceReport> freezeRejectInference(@NotNull @PathVariable Long modelVersionId,
                                                           @RequestBody RejectInferenceBo bo) {
        return R.ok(rejectInferenceService.freezeToModelVersion(modelVersionId, new RejectInferenceConfig(
            bo.getMethod(), bo.getWeightVersion(), bo.getSamplingRate(), bo.getInferredBadRate(),
            bo.getInverseMillsLambda()), bo.getSampleIds()));
    }
}
