package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.domain.bo.RiskModelFairnessEvidenceBo;
import com.folypay.risk.service.ModelExplanation;
import com.folypay.risk.service.ModelExplanationService;
import com.folypay.risk.service.ModelFairnessEvidence;
import com.folypay.risk.service.ModelFairnessEvidenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 模型解释与群体公平性证据查询保存接口。
 */
@Tag(name = "风险模型解释与公平性证据")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/model/explain")
public class ModelExplanationController extends BaseController {

    private final ModelExplanationService explanationService;
    private final ModelFairnessEvidenceService fairnessEvidenceService;

    /** 查询单笔决策的模型解释，敏感变量按 risk:decision:sensitive 权限脱敏。 */
    @Operation(summary = "查询决策模型解释")
    @SaCheckPermission("risk:model:explain")
    @GetMapping("/{decisionId}")
    public R<ModelExplanation> explain(@NotNull @PathVariable Long decisionId) {
        boolean sensitiveAllowed = LoginHelper.isSuperAdmin() || StpUtil.hasPermission("risk:decision:sensitive");
        return R.ok(explanationService.explain(decisionId, sensitiveAllowed));
    }

    /** 查询模型版本的群体公平性证据历史。 */
    @Operation(summary = "查询模型公平性证据")
    @SaCheckPermission("risk:model:query")
    @GetMapping("/fairness/{modelVersionId}")
    public R<List<ModelFairnessEvidence>> fairness(@NotNull @PathVariable Long modelVersionId) {
        return R.ok(fairnessEvidenceService.query(modelVersionId));
    }

    /** 保存模型群体公平性验证证据，未通过结论将阻止版本上线。 */
    @Operation(summary = "保存模型公平性证据")
    @SaCheckPermission("risk:model:add")
    @Log(title = "模型公平性证据", businessType = BusinessType.INSERT)
    @PostMapping("/fairness")
    public R<ModelFairnessEvidence> saveFairness(
        @Validated(AddGroup.class) @RequestBody RiskModelFairnessEvidenceBo bo) {
        return R.ok(fairnessEvidenceService.save(bo));
    }
}
