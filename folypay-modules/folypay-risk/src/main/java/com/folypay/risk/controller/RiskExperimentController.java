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
import com.folypay.risk.core.strategy.ExperimentEvaluationResult;
import com.folypay.risk.domain.bo.RiskExperimentBo;
import com.folypay.risk.domain.bo.RiskExperimentEvaluationBo;
import com.folypay.risk.domain.bo.RiskStrategyApprovalBo;
import com.folypay.risk.domain.vo.RiskExperimentVo;
import com.folypay.risk.service.IRiskExperimentService;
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

/**
 * 风险策略冠军挑战者实验管理接口。
 */
@Tag(name = "风险策略冠军挑战者实验")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/strategy/experiment")
public class RiskExperimentController extends BaseController {

    private final IRiskExperimentService experimentService;

    /** 分页查询实验。 */
    @Operation(summary = "分页查询策略实验")
    @SaCheckPermission(value = {"risk:strategy:list", "risk:operations:list", "risk:operations:query", "risk:operations:experiment"}, mode = SaMode.OR)
    @GetMapping("/list")
    public R<PageResult<RiskExperimentVo>> list(RiskExperimentBo bo, PageQuery pageQuery) {
        return R.ok(experimentService.queryPageList(bo, pageQuery));
    }

    /** 查询实验详情。 */
    @Operation(summary = "查询策略实验详情")
    @SaCheckPermission(value = {"risk:strategy:query", "risk:operations:query", "risk:operations:experiment"}, mode = SaMode.OR)
    @GetMapping("/{experimentId}")
    public R<RiskExperimentVo> getInfo(@NotNull @PathVariable Long experimentId) {
        return R.ok(experimentService.queryById(experimentId));
    }

    /** 创建实验草稿。 */
    @Operation(summary = "创建策略实验草稿")
    @SaCheckPermission(value = {"risk:strategy:add", "risk:operations:experiment"}, mode = SaMode.OR)
    @Log(title = "风险策略实验", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public R<RiskExperimentVo> add(@Validated(AddGroup.class) @RequestBody RiskExperimentBo bo) {
        return R.ok(experimentService.createExperiment(bo));
    }

    /** 修改实验草稿。 */
    @Operation(summary = "修改策略实验草稿")
    @SaCheckPermission(value = {"risk:strategy:edit", "risk:operations:experiment"}, mode = SaMode.OR)
    @Log(title = "风险策略实验", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping
    public R<RiskExperimentVo> edit(@Validated @RequestBody RiskExperimentBo bo) {
        return R.ok(experimentService.updateExperiment(bo));
    }

    /** 启动实验。 */
    @Operation(summary = "启动策略实验")
    @SaCheckPermission(value = {"risk:strategy:edit", "risk:operations:experiment"}, mode = SaMode.OR)
    @Log(title = "风险策略实验启动", businessType = BusinessType.UPDATE)
    @PostMapping("/{experimentId}/start")
    public R<RiskExperimentVo> start(@NotNull @PathVariable Long experimentId) {
        return R.ok(experimentService.start(experimentId));
    }

    /** 暂停实验流量。 */
    @Operation(summary = "暂停策略实验")
    @SaCheckPermission(value = {"risk:strategy:edit", "risk:operations:experiment"}, mode = SaMode.OR)
    @Log(title = "风险策略实验暂停", businessType = BusinessType.UPDATE)
    @PostMapping("/{experimentId}/pause")
    public R<RiskExperimentVo> pause(@NotNull @PathVariable Long experimentId) {
        return R.ok(experimentService.pause(experimentId));
    }

    /** 终止实验，后续流量全部回落冠军。 */
    @Operation(summary = "终止策略实验")
    @SaCheckPermission(value = {"risk:strategy:edit", "risk:operations:experiment"}, mode = SaMode.OR)
    @Log(title = "风险策略实验终止", businessType = BusinessType.UPDATE)
    @PostMapping("/{experimentId}/terminate")
    public R<RiskExperimentVo> terminate(@NotNull @PathVariable Long experimentId,
                                         @RequestBody(required = false) java.util.Map<String, Object> body) {
        String operator = body == null || body.get("operator") == null ? "" : body.get("operator").toString();
        String reason = body == null || body.get("reason") == null ? "" : body.get("reason").toString();
        return R.ok(experimentService.terminate(experimentId, operator, reason));
    }

    /** 记录成熟样本评价，不自动晋级。 */
    @Operation(summary = "记录策略实验成熟样本评价")
    @SaCheckPermission(value = {"risk:strategy:edit", "risk:operations:experiment"}, mode = SaMode.OR)
    @Log(title = "风险策略实验评价", businessType = BusinessType.UPDATE)
    @PostMapping("/{experimentId}/evaluation")
    public R<ExperimentEvaluationResult> evaluate(@NotNull @PathVariable Long experimentId,
                                                  @Validated @RequestBody RiskExperimentEvaluationBo bo) {
        return R.ok(experimentService.recordEvaluation(experimentId, bo));
    }

    /** 满足条件后生成晋级申请。 */
    @Operation(summary = "生成挑战者晋级申请")
    @SaCheckPermission(value = {"risk:strategy:edit", "risk:operations:experiment"}, mode = SaMode.OR)
    @Log(title = "风险策略实验晋级申请", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{experimentId}/promotion-request")
    public R<RiskExperimentVo> requestPromotion(@NotNull @PathVariable Long experimentId) {
        return R.ok(experimentService.requestPromotion(experimentId));
    }

    /** 审批晋级并通过新发布替换冠军。 */
    @Operation(summary = "审批挑战者晋级")
    @SaCheckPermission(value = {"risk:strategy:approve", "risk:operations:experiment"}, mode = SaMode.OR)
    @Log(title = "风险策略实验晋级审批", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PutMapping("/{experimentId}/promotion-approve")
    public R<RiskExperimentVo> approve(@NotNull @PathVariable Long experimentId,
                                       @Validated @RequestBody RiskStrategyApprovalBo bo) {
        return R.ok(experimentService.approvePromotion(experimentId, bo.getApprover(), bo.getOpinion()));
    }

    /** 驳回晋级申请。 */
    @Operation(summary = "驳回挑战者晋级")
    @SaCheckPermission(value = {"risk:strategy:approve", "risk:operations:experiment"}, mode = SaMode.OR)
    @Log(title = "风险策略实验晋级驳回", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PutMapping("/{experimentId}/promotion-reject")
    public R<RiskExperimentVo> reject(@NotNull @PathVariable Long experimentId,
                                      @Validated @RequestBody RiskStrategyApprovalBo bo) {
        return R.ok(experimentService.rejectPromotion(experimentId, bo.getApprover(), bo.getOpinion()));
    }
}
