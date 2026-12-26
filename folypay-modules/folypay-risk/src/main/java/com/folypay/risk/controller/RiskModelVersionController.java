package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.core.model.ModelMonitoringAutoWindow;
import com.folypay.risk.core.model.ModelMonitoringExecution;
import com.folypay.risk.core.model.ModelMonitoringReport;
import com.folypay.risk.core.model.ModelMonitoringWindow;
import com.folypay.risk.domain.bo.RiskModelApprovalBo;
import com.folypay.risk.domain.bo.RiskModelRejectBo;
import com.folypay.risk.domain.bo.RiskModelRetireBo;
import com.folypay.risk.domain.bo.RiskModelVersionBo;
import com.folypay.risk.domain.vo.RiskModelMonitorSnapshotVo;
import com.folypay.risk.domain.vo.RiskModelVersionVo;
import com.folypay.risk.service.IRiskModelVersionService;
import com.folypay.risk.service.ModelMonitoringService;
import com.folypay.risk.service.RiskModelMonitoringAutoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** 风险模型版本、验证门禁、部署、监控和退役管理接口。 */
@Tag(name = "风险模型版本管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/model/version")
public class RiskModelVersionController extends BaseController {
    private final IRiskModelVersionService modelVersionService;
    private final ModelMonitoringService monitoringService;
    private final RiskModelMonitoringAutoService autoMonitoringService;

    /** 分页查询模型版本。 */
    @Operation(summary = "分页查询模型版本")
    @SaCheckPermission("risk:model:list")
    @GetMapping("/list")
    public R<PageResult<RiskModelVersionVo>> list(RiskModelVersionBo bo, PageQuery pageQuery) {
        return R.ok(modelVersionService.queryPageList(bo, pageQuery));
    }

    /** 查询模型全部历史版本。 */
    @Operation(summary = "查询模型全部历史版本")
    @SaCheckPermission(value = {"risk:model:query", "risk:monitor:list", "risk:monitor:query"}, mode = SaMode.OR)
    @GetMapping("/history/{modelId}")
    public R<List<RiskModelVersionVo>> history(@NotNull @PathVariable Long modelId) {
        return R.ok(modelVersionService.queryByModelId(modelId));
    }

    /** 查询模型版本详情。 */
    @Operation(summary = "查询模型版本详情")
    @SaCheckPermission(value = {"risk:model:query", "risk:monitor:list", "risk:monitor:query"}, mode = SaMode.OR)
    @GetMapping("/{modelVersionId}")
    public R<RiskModelVersionVo> getInfo(@NotNull @PathVariable Long modelVersionId) {
        return R.ok(modelVersionService.queryById(modelVersionId));
    }

    /** 登记模型版本及制品。 */
    @Operation(summary = "登记模型版本及制品")
    @SaCheckPermission("risk:model:add")
    @Log(title = "风险模型版本", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskModelVersionVo> add(@Validated(AddGroup.class) @RequestBody RiskModelVersionBo bo) {
        return R.ok(modelVersionService.createNewVersion(bo));
    }

    /** 修改尚无验证记录的草稿版本。 */
    @Operation(summary = "修改模型草稿版本")
    @SaCheckPermission("risk:model:edit")
    @Log(title = "风险模型版本", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated({AddGroup.class, EditGroup.class}) @RequestBody RiskModelVersionBo bo) {
        return toAjax(modelVersionService.updateByBo(bo));
    }

    /** 独立验证与制品门禁通过后批准。 */
    @Operation(summary = "批准模型版本")
    @SaCheckPermission("risk:model:deploy")
    @Log(title = "风险模型版本批准", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PutMapping("/{modelVersionId}/approve")
    public R<RiskModelVersionVo> approve(@NotNull @PathVariable Long modelVersionId,
                                         @Validated @RequestBody RiskModelApprovalBo bo) {
        return R.ok(modelVersionService.approve(modelVersionId, bo.getApproverId(), bo.getOpinion(), bo.getArtifactContent()));
    }

    /** 将已批准版本部署为冠军。 */
    @Operation(summary = "部署模型冠军版本")
    @SaCheckPermission("risk:model:deploy")
    @Log(title = "风险模型部署", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PutMapping("/{modelVersionId}/deploy")
    public R<RiskModelVersionVo> deploy(@NotNull @PathVariable Long modelVersionId) {
        return R.ok(modelVersionService.deploy(modelVersionId));
    }

    /** 驳回待审批模型版本并保留驳回人与原因。 */
    @Operation(summary = "驳回模型版本")
    @SaCheckPermission("risk:model:deploy")
    @Log(title = "风险模型版本驳回", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PutMapping("/{modelVersionId}/reject")
    public R<RiskModelVersionVo> reject(@NotNull @PathVariable Long modelVersionId,
                                        @Validated @RequestBody RiskModelRejectBo bo) {
        return R.ok(modelVersionService.reject(modelVersionId, bo.getApproverId(), bo.getOpinion()));
    }

    /** 将已批准但未部署的版本标记为备用版本。 */
    @Operation(summary = "标记模型备用版本")
    @SaCheckPermission("risk:model:deploy")
    @Log(title = "风险模型备用版本", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{modelVersionId}/standby")
    public R<RiskModelVersionVo> standby(@NotNull @PathVariable Long modelVersionId,
                                         @Validated @RequestBody RiskModelRetireBo bo) {
        return R.ok(modelVersionService.standby(modelVersionId, bo.getOperatorId(), bo.getReason()));
    }

    /** 对固定窗口执行模型监控并输出告警及评估任务标记。 */
    @Operation(summary = "执行模型分布、质量和成熟效果监控")
    @SaCheckPermission(value = {"risk:model:query", "risk:monitor:list", "risk:monitor:query"}, mode = SaMode.OR)
    @Log(title = "风险模型监控", businessType = BusinessType.OTHER)
    @PostMapping("/{modelVersionId}/monitor")
    public R<ModelMonitoringReport> monitor(@NotNull @PathVariable Long modelVersionId,
                                            @Validated @RequestBody ModelMonitoringWindow window) {
        if (window == null || !Objects.equals(modelVersionId, window.modelVersionId())) {
            throw new ServiceException("监控窗口与路径中的模型版本不一致");
        }
        return R.ok(monitoringService.monitor(window));
    }

    /** 自动从决策证据和成熟标签取值并保存监控窗口快照。 */
    @Operation(summary = "自动触发模型监控取值与评估任务")
    @SaCheckPermission(value = {"risk:model:query", "risk:monitor:list", "risk:monitor:query"}, mode = SaMode.OR)
    @Log(title = "风险模型自动监控", businessType = BusinessType.OTHER)
    @PostMapping("/{modelVersionId}/monitor/auto")
    public R<ModelMonitoringExecution> autoMonitor(@NotNull @PathVariable Long modelVersionId,
                                                   @Validated @RequestBody ModelMonitoringAutoWindow window) {
        if (window == null || !Objects.equals(modelVersionId, window.modelVersionId())) {
            throw new ServiceException("自动监控窗口与路径中的模型版本不一致");
        }
        return R.ok(autoMonitoringService.monitor(window));
    }

    /** 查询指定模型版本的监控快照历史与告警记录。 */
    @Operation(summary = "查询模型监控报告与告警历史")
    @SaCheckPermission(value = {"risk:model:query", "risk:monitor:list", "risk:monitor:query"}, mode = SaMode.OR)
    @GetMapping("/{modelVersionId}/monitor/reports")
    public R<List<RiskModelMonitorSnapshotVo>> monitorReports(
        @NotNull @PathVariable Long modelVersionId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
        @RequestParam(required = false) String windowType) {
        return R.ok(autoMonitoringService.reports(modelVersionId, from, to, windowType));
    }

    /** 授权退役并保留历史制品与调用证据。 */
    @Operation(summary = "授权退役模型版本")
    @SaCheckPermission("risk:model:retire")
    @Log(title = "风险模型退役", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PutMapping("/{modelVersionId}/retire")
    public R<RiskModelVersionVo> retire(@NotNull @PathVariable Long modelVersionId,
                                        @Validated @RequestBody RiskModelRetireBo bo) {
        return R.ok(modelVersionService.retire(modelVersionId, bo.getOperatorId(), bo.getReason()));
    }

    /** 历史版本删除请求始终被服务层拒绝。 */
    @Operation(summary = "删除模型历史版本（服务层禁止删除）")
    @SaCheckPermission("risk:model:remove")
    @Log(title = "风险模型历史版本", businessType = BusinessType.DELETE)
    @DeleteMapping("/{modelVersionIds}")
    public R<Void> remove(@NotEmpty @PathVariable Long[] modelVersionIds) {
        return toAjax(modelVersionService.deleteWithValidByIds(List.of(modelVersionIds), true));
    }
}
