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
import com.folypay.risk.core.strategy.StrategyGuardrailMetrics;
import com.folypay.risk.core.strategy.StrategyGuardrailResult;
import com.folypay.risk.domain.bo.RiskStrategyApprovalBo;
import com.folypay.risk.domain.bo.RiskStrategyReleaseBo;
import com.folypay.risk.domain.bo.RiskStrategyRollbackBo;
import com.folypay.risk.domain.vo.RiskStrategyReleaseVo;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 风险策略发布、灰度、护栏和回滚管理接口。
 */
@Tag(name = "风险策略发布管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/strategy/release")
public class RiskStrategyReleaseController extends BaseController {

    private final IRiskStrategyReleaseService strategyReleaseService;

    /** 分页查询发布记录。 */
    @Operation(summary = "分页查询发布记录")
    @SaCheckPermission("risk:strategy:list")
    @GetMapping("/list")
    public R<PageResult<RiskStrategyReleaseVo>> list(RiskStrategyReleaseBo bo, PageQuery pageQuery) {
        return R.ok(strategyReleaseService.queryPageList(bo, pageQuery));
    }

    /** 查询策略发布历史。 */
    @Operation(summary = "查询策略发布历史")
    @SaCheckPermission("risk:strategy:query")
    @GetMapping("/history/{strategyId}")
    public R<List<RiskStrategyReleaseVo>> history(@NotNull @PathVariable Long strategyId) {
        return R.ok(strategyReleaseService.queryByStrategyId(strategyId));
    }

    /** 查询发布详情。 */
    @Operation(summary = "查询发布详情")
    @SaCheckPermission("risk:strategy:query")
    @GetMapping("/{releaseId}")
    public R<RiskStrategyReleaseVo> getInfo(@NotNull @PathVariable Long releaseId) {
        return R.ok(strategyReleaseService.queryById(releaseId));
    }

    /** 创建发布申请。 */
    @Operation(summary = "创建策略发布申请")
    @SaCheckPermission("risk:strategy:add")
    @Log(title = "风险策略发布", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskStrategyReleaseVo> add(@Validated(AddGroup.class) @RequestBody RiskStrategyReleaseBo bo) {
        return R.ok(strategyReleaseService.createRelease(bo));
    }

    /** 复核门禁并批准发布。 */
    @Operation(summary = "审批策略发布")
    @SaCheckPermission("risk:strategy:approve")
    @Log(title = "风险策略发布审批", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PutMapping("/{releaseId}/approve")
    public R<RiskStrategyReleaseVo> approve(@NotNull @PathVariable Long releaseId,
                                            @Validated @RequestBody RiskStrategyApprovalBo bo) {
        return R.ok(strategyReleaseService.approve(releaseId, bo.getApprover(), bo.getOpinion()));
    }

    /** 按生效时间激活发布。 */
    @Operation(summary = "激活策略发布")
    @SaCheckPermission("risk:strategy:publish")
    @Log(title = "风险策略发布生效", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{releaseId}/activate")
    public R<RiskStrategyReleaseVo> activate(@NotNull @PathVariable Long releaseId) {
        return R.ok(strategyReleaseService.activate(releaseId));
    }

    /** 暂停继续放量。 */
    @Operation(summary = "暂停策略继续放量")
    @SaCheckPermission("risk:strategy:edit")
    @Log(title = "风险策略暂停放量", businessType = BusinessType.UPDATE)
    @PostMapping("/{releaseId}/pause")
    public R<RiskStrategyReleaseVo> pause(@NotNull @PathVariable Long releaseId) {
        return R.ok(strategyReleaseService.pause(releaseId));
    }

    /** 停止发布。 */
    @Operation(summary = "停止策略发布")
    @SaCheckPermission("risk:strategy:edit")
    @Log(title = "风险策略停止发布", businessType = BusinessType.UPDATE)
    @PostMapping("/{releaseId}/stop")
    public R<RiskStrategyReleaseVo> stop(@NotNull @PathVariable Long releaseId) {
        return R.ok(strategyReleaseService.stop(releaseId));
    }

    /** 创建新增记录式回滚申请。 */
    @Operation(summary = "创建策略回滚发布记录")
    @SaCheckPermission("risk:strategy:rollback")
    @Log(title = "风险策略回滚", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{currentReleaseId}/rollback")
    public R<RiskStrategyReleaseVo> rollback(@NotNull @PathVariable Long currentReleaseId,
                                             @Validated @RequestBody RiskStrategyRollbackBo bo) {
        return R.ok(strategyReleaseService.createRollback(currentReleaseId, bo));
    }

    /** 执行护栏并在越界时暂停放量。 */
    @Operation(summary = "执行策略发布护栏")
    @SaCheckPermission("risk:strategy:guardrail")
    @Log(title = "风险策略发布护栏", businessType = BusinessType.UPDATE)
    @PostMapping("/{releaseId}/guardrail")
    public R<StrategyGuardrailResult> guardrail(@NotNull @PathVariable Long releaseId,
                                                @Validated @RequestBody StrategyGuardrailMetrics metrics) {
        return R.ok(strategyReleaseService.evaluateGuardrail(releaseId, metrics));
    }
}
