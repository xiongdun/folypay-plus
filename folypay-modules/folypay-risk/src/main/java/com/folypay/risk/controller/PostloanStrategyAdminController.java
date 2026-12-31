package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.PostloanStrategyActionBo;
import com.folypay.risk.domain.bo.PostloanStrategyCreateBo;
import com.folypay.risk.domain.bo.PostloanStrategyPreviewBo;
import com.folypay.risk.domain.vo.PostloanStrategyVersionVo;
import com.folypay.risk.service.PostloanStrategyAdminService;
import com.folypay.risk.service.PostloanStrategyObservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/** 贷后策略后管：结构化配置、只读试算、受控发布和观察。 */
@Tag(name = "贷后策略管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/postloan-strategy")
public class PostloanStrategyAdminController extends BaseController {

    private final PostloanStrategyAdminService adminService;
    private final PostloanStrategyObservationService observationService;

    @Operation(summary = "分页查询贷后策略版本")
    @SaCheckPermission("risk:postloan:list")
    @GetMapping("/list")
    public R<PageResult<PostloanStrategyVersionVo>> list(@RequestParam(required = false) String strategyCode,
                                                          @RequestParam(required = false) String status,
                                                          @RequestParam(required = false) String mode,
                                                          @RequestParam(required = false) String productCode,
                                                          @RequestParam(required = false) String overdueStage,
                                                          PageQuery pageQuery) {
        return R.ok(adminService.queryPage(strategyCode, status, mode, productCode, overdueStage, pageQuery));
    }

    @Operation(summary = "查询贷后策略版本详情")
    @SaCheckPermission("risk:postloan:query")
    @GetMapping("/{versionId}")
    public R<PostloanStrategyVersionVo> detail(@PathVariable Long versionId) {
        return R.ok(adminService.detail(versionId));
    }

    @Operation(summary = "只读试算贷后策略事件")
    @SaCheckPermission(value = {"risk:postloan:add", "risk:postloan:query"}, mode = SaMode.OR)
    @PostMapping("/preview")
    public R<PostloanStrategyAdminService.PreviewResult> preview(@Valid @RequestBody PostloanStrategyPreviewBo bo) {
        return R.ok(adminService.preview(bo));
    }

    @Operation(summary = "创建结构化贷后策略并提交审批")
    @SaCheckPermission("risk:postloan:add")
    @Log(title = "贷后策略管理", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<PostloanStrategyVersionVo> create(@Valid @RequestBody PostloanStrategyCreateBo bo) {
        return R.ok(adminService.create(bo, actor()));
    }

    @Operation(summary = "独立审批贷后策略")
    @SaCheckPermission("risk:postloan:approve")
    @Log(title = "贷后策略审批", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{versionId}/approve")
    public R<PostloanStrategyVersionVo> approve(@PathVariable Long versionId,
                                                @Valid @RequestBody PostloanStrategyActionBo bo) {
        return R.ok(adminService.approve(versionId, actor(), bo.getReason()));
    }

    @Operation(summary = "驳回贷后策略")
    @SaCheckPermission("risk:postloan:approve")
    @Log(title = "贷后策略审批", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{versionId}/reject")
    public R<PostloanStrategyVersionVo> reject(@PathVariable Long versionId,
                                               @Valid @RequestBody PostloanStrategyActionBo bo) {
        return R.ok(adminService.reject(versionId, actor(), bo.getReason()));
    }

    @Operation(summary = "激活贷后策略版本")
    @SaCheckPermission("risk:postloan:publish")
    @Log(title = "贷后策略发布", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{versionId}/activate")
    public R<PostloanStrategyVersionVo> activate(@PathVariable Long versionId,
                                                 @Valid @RequestBody PostloanStrategyActionBo bo) {
        return R.ok(adminService.activate(versionId, bo, actor()));
    }

    @Operation(summary = "暂停贷后策略版本")
    @SaCheckPermission("risk:postloan:publish")
    @Log(title = "贷后策略暂停", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{versionId}/pause")
    public R<PostloanStrategyVersionVo> pause(@PathVariable Long versionId,
                                              @Valid @RequestBody PostloanStrategyActionBo bo) {
        return R.ok(adminService.pause(versionId, bo, actor()));
    }

    @Operation(summary = "停止贷后策略版本")
    @SaCheckPermission("risk:postloan:publish")
    @Log(title = "贷后策略停止", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{versionId}/stop")
    public R<PostloanStrategyVersionVo> stop(@PathVariable Long versionId,
                                             @Valid @RequestBody PostloanStrategyActionBo bo) {
        return R.ok(adminService.stop(versionId, bo, actor()));
    }

    @Operation(summary = "申请回滚贷后策略")
    @SaCheckPermission("risk:postloan:rollback")
    @Log(title = "贷后策略回滚申请", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{versionId}/rollback")
    public R<PostloanStrategyVersionVo> rollback(@PathVariable Long versionId,
                                                 @Valid @RequestBody PostloanStrategyActionBo bo) {
        return R.ok(adminService.requestRollback(versionId, bo, actor()));
    }

    @Operation(summary = "查询候选版本差异和成熟效果")
    @SaCheckPermission(value = {"risk:postloan:observation", "risk:postloan:query"}, mode = SaMode.OR)
    @GetMapping("/{versionId}/observation")
    public R<PostloanStrategyObservationService.ObservationVo> observation(
        @PathVariable Long versionId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
        @RequestParam(defaultValue = "20") int limit) {
        return R.ok(observationService.observe(versionId, from, to, limit));
    }

    private String actor() {
        return StpUtil.getLoginIdAsString();
    }
}
