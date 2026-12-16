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
import com.folypay.risk.core.strategy.StrategyRegressionReport;
import com.folypay.risk.domain.bo.RiskStrategyApprovalBo;
import com.folypay.risk.domain.bo.RiskStrategyRegressionBo;
import com.folypay.risk.domain.bo.RiskStrategyVersionBo;
import com.folypay.risk.domain.vo.RiskStrategyNodeVo;
import com.folypay.risk.domain.vo.RiskStrategyVersionVo;
import com.folypay.risk.service.IRiskStrategyNodeService;
import com.folypay.risk.service.IRiskStrategyVersionService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 风险策略版本、校验、回归和审批管理接口。
 */
@Tag(name = "风险策略版本管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/strategy/version")
public class RiskStrategyVersionController extends BaseController {

    private final IRiskStrategyVersionService strategyVersionService;
    private final IRiskStrategyNodeService strategyNodeService;

    /** 分页查询策略版本。 */
    @Operation(summary = "分页查询策略版本")
    @SaCheckPermission("risk:strategy:list")
    @GetMapping("/list")
    public R<PageResult<RiskStrategyVersionVo>> list(RiskStrategyVersionBo bo, PageQuery pageQuery) {
        return R.ok(strategyVersionService.queryPageList(bo, pageQuery));
    }

    /** 查询策略全部历史版本。 */
    @Operation(summary = "查询策略全部历史版本")
    @SaCheckPermission("risk:strategy:query")
    @GetMapping("/history/{strategyId}")
    public R<List<RiskStrategyVersionVo>> history(@NotNull @PathVariable Long strategyId) {
        return R.ok(strategyVersionService.queryByStrategyId(strategyId));
    }

    /** 查询版本详情。 */
    @Operation(summary = "查询策略版本详情")
    @SaCheckPermission("risk:strategy:query")
    @GetMapping("/{strategyVersionId}")
    public R<RiskStrategyVersionVo> getInfo(@NotNull @PathVariable Long strategyVersionId) {
        return R.ok(strategyVersionService.queryById(strategyVersionId));
    }

    /** 查询版本节点快照。 */
    @Operation(summary = "查询版本节点快照")
    @SaCheckPermission("risk:strategy:query")
    @GetMapping("/{strategyVersionId}/nodes")
    public R<List<RiskStrategyNodeVo>> nodes(@NotNull @PathVariable Long strategyVersionId) {
        return R.ok(strategyNodeService.queryByVersionId(strategyVersionId));
    }

    /** 创建独立策略草稿版本。 */
    @Operation(summary = "创建独立策略草稿版本")
    @SaCheckPermission("risk:strategy:add")
    @Log(title = "风险策略版本", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskStrategyVersionVo> add(@Validated(AddGroup.class) @RequestBody RiskStrategyVersionBo bo) {
        return R.ok(strategyVersionService.createNewVersion(bo));
    }

    /** 修改草稿并使原审批门禁失效。 */
    @Operation(summary = "修改策略草稿版本")
    @SaCheckPermission("risk:strategy:edit")
    @Log(title = "风险策略版本", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<Void> edit(@Validated(EditGroup.class) @RequestBody RiskStrategyVersionBo bo) {
        return toAjax(strategyVersionService.updateByBo(bo));
    }

    /** 从历史版本复制新草稿。 */
    @Operation(summary = "从历史版本复制新草稿")
    @SaCheckPermission("risk:strategy:add")
    @Log(title = "风险策略版本", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{sourceVersionId}/copy")
    public R<RiskStrategyVersionVo> copy(@NotNull @PathVariable Long sourceVersionId,
                                         @RequestParam(required = false) String changeSummary) {
        return R.ok(strategyVersionService.copyForEdit(sourceVersionId, changeSummary));
    }

    /** 执行静态编译与依赖检查。 */
    @Operation(summary = "执行静态编译与依赖检查")
    @SaCheckPermission("risk:strategy:validate")
    @Log(title = "风险策略静态校验", businessType = BusinessType.UPDATE)
    @PostMapping("/{strategyVersionId}/validate")
    public R<RiskStrategyVersionVo> validate(@NotNull @PathVariable Long strategyVersionId) {
        return R.ok(strategyVersionService.validateVersion(strategyVersionId));
    }

    /** 执行历史样本回归和差异门禁。 */
    @Operation(summary = "执行历史样本回归和差异门禁")
    @SaCheckPermission("risk:strategy:regress")
    @Log(title = "风险策略历史样本回归", businessType = BusinessType.UPDATE)
    @PostMapping("/{strategyVersionId}/regression")
    public R<StrategyRegressionReport> regress(@NotNull @PathVariable Long strategyVersionId,
                                               @Validated @RequestBody RiskStrategyRegressionBo bo) {
        return R.ok(strategyVersionService.runRegression(strategyVersionId, bo.getSamples(),
            bo.getAllowedDifferenceRate()));
    }

    /** 全部门禁通过后批准版本。 */
    @Operation(summary = "审批策略版本")
    @SaCheckPermission("risk:strategy:approve")
    @Log(title = "风险策略版本审批", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PutMapping("/{strategyVersionId}/approve")
    public R<RiskStrategyVersionVo> approve(@NotNull @PathVariable Long strategyVersionId,
                                            @Validated @RequestBody RiskStrategyApprovalBo bo) {
        return R.ok(strategyVersionService.approve(strategyVersionId, bo.getApprover(), bo.getOpinion()));
    }
}
