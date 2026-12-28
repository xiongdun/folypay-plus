package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.encrypt.annotation.ApiEncrypt;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.domain.bo.RiskDecisionBo;
import com.folypay.risk.domain.vo.DecisionReplayReportVo;
import com.folypay.risk.domain.vo.RiskDecisionDetailVo;
import com.folypay.risk.domain.vo.RiskDecisionVo;
import com.folypay.risk.dubbo.RiskDecisionOpenApiContract;
import com.folypay.risk.service.DecisionEvidenceQueryService;
import com.folypay.risk.service.DecisionReassessmentService;
import com.folypay.risk.service.DecisionReplayService;
import com.folypay.risk.service.IRiskDecisionService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 风险决策在线、归档证据查询及确定性回放接口。
 */
@Tag(name = "风险决策证据管理", description = RiskDecisionOpenApiContract.ERROR_CODES)
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/decision")
public class RiskDecisionController extends BaseController {

    private final IRiskDecisionService decisionService;
    private final DecisionEvidenceQueryService evidenceQueryService;
    private final DecisionReplayService replayService;
    private final DecisionReassessmentService reassessmentService;

    /** 分页查询在线决策摘要。 */
    @Operation(summary = "分页查询在线决策摘要", description = RiskDecisionOpenApiContract.MANAGEMENT_LIST_CALL)
    @SaCheckPermission("risk:decision:list")
    @GetMapping("/list")
    public R<PageResult<RiskDecisionVo>> list(RiskDecisionBo bo, PageQuery pageQuery) {
        return R.ok(decisionService.queryPageList(bo, pageQuery));
    }

    /** 查询在线完整证据并记录访问审计。 */
    @Operation(summary = "查询在线决策完整证据", description = RiskDecisionOpenApiContract.MANAGEMENT_DETAIL_CALL
        + "；不存在对应 DECISION_NOT_FOUND，敏感字段按 risk:decision:sensitive 脱敏")
    @ApiEncrypt(response = true)
    @SaCheckPermission("risk:decision:query")
    @Log(title = "在线风险证据访问", businessType = BusinessType.OTHER)
    @GetMapping("/{decisionId}")
    public R<RiskDecisionDetailVo> getInfo(@NotNull @PathVariable Long decisionId) {
        return R.ok(evidenceQueryService.getOnlineDetail(decisionId));
    }

    /** 使用与在线详情相同的权限查询归档完整证据。 */
    @Operation(summary = "查询归档决策完整证据")
    @ApiEncrypt(response = true)
    @SaCheckPermission("risk:decision:query")
    @Log(title = "归档风险证据访问", businessType = BusinessType.OTHER)
    @GetMapping("/archive/{decisionId}")
    public R<RiskDecisionDetailVo> getArchiveInfo(@NotNull @PathVariable Long decisionId) {
        return R.ok(evidenceQueryService.getArchivedDetail(decisionId));
    }

    /** 加验、补件或资料新版本触发关联重评，原决策保持不变。 */
    @Operation(summary = "触发关联原决策的重新评估")
    @SaCheckPermission("risk:decision:reassess")
    @Log(title = "风险决策关联重评", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{decisionId}/reassess")
    public R<RemoteRiskDecisionVo> reassess(@NotNull @PathVariable Long decisionId,
                                            @RequestParam(defaultValue = "SUPPLEMENT") String triggerType,
                                            @RequestBody RemoteRiskDecisionBo request) {
        return R.ok(reassessmentService.reassessAsync(decisionId, request, triggerType));
    }

    /** 使用原快照及历史制品回放，不读取当前外部数据。 */
    @Operation(summary = "按原快照和历史制品回放决策")
    @SaCheckPermission("risk:decision:replay")
    @Log(title = "风险决策确定性回放", businessType = BusinessType.OTHER)
    @PostMapping("/{decisionId}/replay")
    public R<DecisionReplayReportVo> replay(@NotNull @PathVariable Long decisionId) {
        return R.ok(replayService.replay(decisionId));
    }
}
