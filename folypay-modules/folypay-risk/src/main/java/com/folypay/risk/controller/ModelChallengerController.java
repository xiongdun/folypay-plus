package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.core.model.ModelChallengerEvaluation;
import com.folypay.risk.domain.bo.RiskExperimentBo;
import com.folypay.risk.domain.bo.RiskModelChallengerApprovalBo;
import com.folypay.risk.domain.bo.RiskModelChallengerExitBo;
import com.folypay.risk.domain.vo.RiskExperimentVo;
import com.folypay.risk.service.ModelChallengerService;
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
 * 模型冠军挑战者实验、晋级审批与退出回退接口。
 */
@Tag(name = "风险模型挑战者治理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/model/challenger")
public class ModelChallengerController extends BaseController {

    private final ModelChallengerService challengerService;

    @Operation(summary = "查询模型挑战者实验列表")
    @SaCheckPermission(value = {"risk:model:query", "risk:monitor:list", "risk:monitor:query"}, mode = SaMode.OR)
    @GetMapping("/list")
    public R<List<RiskExperimentVo>> list(@RequestParam(required = false) String sceneCode,
                                          @RequestParam(required = false) String experimentStatus) {
        return R.ok(challengerService.listExperiments(sceneCode, experimentStatus));
    }

    @Operation(summary = "创建模型挑战者实验")
    @SaCheckPermission(value = {"risk:model:challenger", "risk:monitor:config", "risk:monitor:alert"}, mode = SaMode.OR)
    @Log(title = "模型挑战者实验", businessType = BusinessType.INSERT)
    @PostMapping
    public R<RiskExperimentVo> create(@Validated(AddGroup.class) @RequestBody RiskExperimentBo bo) {
        return R.ok(challengerService.createExperiment(bo));
    }

    @Operation(summary = "查询模型挑战者实验")
    @SaCheckPermission(value = {"risk:model:query", "risk:monitor:list", "risk:monitor:query"}, mode = SaMode.OR)
    @GetMapping("/{experimentId}")
    public R<RiskExperimentVo> getInfo(@NotNull @PathVariable Long experimentId) {
        return R.ok(challengerService.queryExperiment(experimentId));
    }

    @Operation(summary = "启动模型挑战者实验")
    @SaCheckPermission(value = {"risk:model:challenger", "risk:monitor:config", "risk:monitor:alert"}, mode = SaMode.OR)
    @Log(title = "模型挑战者实验启动", businessType = BusinessType.UPDATE)
    @PostMapping("/{experimentId}/start")
    public R<RiskExperimentVo> start(@NotNull @PathVariable Long experimentId) {
        return R.ok(challengerService.start(experimentId, null));
    }

    @Operation(summary = "记录模型挑战者成熟表现评价")
    @SaCheckPermission(value = {"risk:model:challenger", "risk:monitor:config", "risk:monitor:alert"}, mode = SaMode.OR)
    @Log(title = "模型挑战者实验评价", businessType = BusinessType.UPDATE)
    @PostMapping("/{experimentId}/evaluation")
    public R<ModelChallengerEvaluation> evaluate(@NotNull @PathVariable Long experimentId) {
        return R.ok(challengerService.recordEvaluation(experimentId, null));
    }

    @Operation(summary = "申请挑战者晋级")
    @SaCheckPermission(value = {"risk:model:challenger", "risk:monitor:config", "risk:monitor:alert"}, mode = SaMode.OR)
    @Log(title = "模型挑战者晋级申请", businessType = BusinessType.UPDATE)
    @PostMapping("/{experimentId}/promotion-request")
    public R<RiskExperimentVo> requestPromotion(@NotNull @PathVariable Long experimentId) {
        return R.ok(challengerService.requestPromotion(experimentId, null));
    }

    @Operation(summary = "审批挑战者晋级")
    @SaCheckPermission(value = {"risk:model:deploy", "risk:monitor:alert"}, mode = SaMode.OR)
    @Log(title = "模型挑战者晋级审批", businessType = BusinessType.GRANT)
    @PutMapping("/{experimentId}/promotion-approve")
    public R<RiskExperimentVo> approve(@NotNull @PathVariable Long experimentId,
                                       @Validated @RequestBody RiskModelChallengerApprovalBo bo) {
        return R.ok(challengerService.approvePromotion(experimentId, bo.getApprover(), bo.getOpinion(), null));
    }

    @Operation(summary = "退出挑战者并回落原冠军")
    @SaCheckPermission(value = {"risk:model:deploy", "risk:monitor:alert"}, mode = SaMode.OR)
    @Log(title = "模型挑战者退出回退", businessType = BusinessType.GRANT)
    @PostMapping("/{experimentId}/exit")
    public R<RiskExperimentVo> exit(@NotNull @PathVariable Long experimentId,
                                    @Validated @RequestBody RiskModelChallengerExitBo bo) {
        return R.ok(challengerService.exit(experimentId, bo.getOperator(), bo.getReason(), null));
    }
}
