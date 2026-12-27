package com.folypay.risk.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.encrypt.annotation.ApiEncrypt;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.redis.annotation.RepeatSubmit;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.common.web.core.BaseController;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.bo.RiskReviewAssignBo;
import com.folypay.risk.domain.bo.RiskReviewCompleteBo;
import com.folypay.risk.domain.bo.RiskReviewSupplementBo;
import com.folypay.risk.domain.bo.RiskReviewTaskBo;
import com.folypay.risk.domain.vo.RiskDecisionVo;
import com.folypay.risk.domain.vo.RiskReviewDetailVo;
import com.folypay.risk.domain.vo.RiskReviewTaskVo;
import com.folypay.risk.service.IRiskDecisionService;
import com.folypay.risk.service.IRiskReviewService;
import com.folypay.risk.service.IRiskReviewTaskService;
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
 * 风险人工复审队列、双人复核、补件及结果恢复管理接口。
 */
@Tag(name = "风险人工复审管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/review")
public class RiskReviewController extends BaseController {

    private final IRiskReviewTaskService reviewTaskService;
    private final IRiskReviewService reviewService;
    private final IRiskDecisionService decisionService;

    /** 分页查询复审队列。 */
    @Operation(summary = "分页查询人工复审队列")
    @SaCheckPermission("risk:review:list")
    @GetMapping("/list")
    public R<PageResult<RiskReviewTaskVo>> list(RiskReviewTaskBo bo, PageQuery pageQuery) {
        return R.ok(reviewTaskService.queryQueue(bo, pageQuery));
    }

    /** 查询机器依据；无敏感权限时隐藏变量值、报文和补件材料地址。 */
    @Operation(summary = "查询复审机器证据详情")
    @ApiEncrypt(response = true)
    @SaCheckPermission("risk:review:query")
    @Log(title = "复审机器证据访问", businessType = BusinessType.OTHER)
    @GetMapping("/{reviewTaskId}")
    public R<RiskReviewDetailVo> getInfo(@NotNull @PathVariable Long reviewTaskId) {
        boolean sensitiveAllowed = LoginHelper.isSuperAdmin() || StpUtil.hasPermission("risk:review:sensitive");
        return R.ok(reviewTaskService.getDetail(reviewTaskId, LoginHelper.getUserId(), sensitiveAllowed));
    }

    /** 原子领取任务。 */
    @Operation(summary = "领取人工复审任务")
    @SaCheckPermission("risk:review:claim")
    @Log(title = "人工复审任务领取", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{reviewTaskId}/claim")
    public R<RiskReviewTaskVo> claim(@NotNull @PathVariable Long reviewTaskId) {
        return R.ok(reviewTaskService.claim(reviewTaskId, LoginHelper.getUserId(), LoginHelper.getUsername()));
    }

    /** 分派待领取任务。 */
    @Operation(summary = "分派人工复审任务")
    @SaCheckPermission("risk:review:assign")
    @Log(title = "人工复审任务分派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{reviewTaskId}/assign")
    public R<RiskReviewTaskVo> assign(@NotNull @PathVariable Long reviewTaskId,
                                      @Validated @RequestBody RiskReviewAssignBo bo) {
        return R.ok(reviewTaskService.assign(reviewTaskId, bo.getAssigneeId(), bo.getAssigneeName(),
            LoginHelper.getUserId(), LoginHelper.getUsername()));
    }

    /** 提交首次人工结论，不直接形成最终结果。 */
    @Operation(summary = "提交人工复审意见")
    @ApiEncrypt(response = true)
    @SaCheckPermission("risk:review:submit")
    @Log(title = "人工复审提交", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PostMapping("/{reviewTaskId}/submit")
    public R<RiskDecisionVo> submit(@NotNull @PathVariable Long reviewTaskId,
                                    @Validated @RequestBody RiskReviewCompleteBo bo) {
        RiskDecision decision = reviewService.completeReview(decisionId(reviewTaskId),
            reviewTaskId, bo.getFinalResult(), bo.getReasonCode(), bo.getOpinion(),
            LoginHelper.getUserId(), LoginHelper.getUsername());
        return R.ok(decisionService.queryById(decision.getDecisionId()));
    }

    /** 不同复核人确认首次意见并形成最终结果。 */
    @Operation(summary = "双人复核人工结论")
    @SaCheckPermission("risk:review:secondReview")
    @Log(title = "人工复审双人复核", businessType = BusinessType.GRANT)
    @RepeatSubmit
    @PostMapping("/{reviewTaskId}/second-review")
    public R<RiskDecisionVo> secondReview(@NotNull @PathVariable Long reviewTaskId,
                                          @Validated @RequestBody RiskReviewCompleteBo bo) {
        RiskDecision decision = reviewService.secondReview(decisionId(reviewTaskId),
            reviewTaskId, bo.getFinalResult(), bo.getReasonCode(), bo.getOpinion(),
            LoginHelper.getUserId(), LoginHelper.getUsername());
        return R.ok(decisionService.queryById(decision.getDecisionId()));
    }

    /** 登记补件项目和期限。 */
    @Operation(summary = "要求客户补件")
    @SaCheckPermission("risk:review:supplement")
    @Log(title = "人工复审补件要求", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{reviewTaskId}/supplement/request")
    public R<RiskReviewTaskVo> requestSupplement(@NotNull @PathVariable Long reviewTaskId,
                                                 @Validated @RequestBody RiskReviewSupplementBo bo) {
        return R.ok(toTaskVo(reviewService.requestSupplement(reviewTaskId, bo.getItems(), bo.getSupplementUri(),
            bo.getDeadline(), bo.getOpinion(), LoginHelper.getUserId(), LoginHelper.getUsername())));
    }

    /** 提交补件材料并回到原任务复审。 */
    @Operation(summary = "提交补件材料")
    @SaCheckPermission("risk:review:supplement")
    @Log(title = "人工复审补件提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{reviewTaskId}/supplement/submit")
    public R<RiskReviewTaskVo> submitSupplement(@NotNull @PathVariable Long reviewTaskId,
                                                @Validated @RequestBody RiskReviewSupplementBo bo) {
        return R.ok(toTaskVo(reviewService.submitSupplement(reviewTaskId, bo.getItems(), bo.getSupplementUri(),
            bo.getOpinion(), LoginHelper.getUserId(), LoginHelper.getUsername())));
    }

    /** 以新流水号重评，原决策ID由服务端绑定。 */
    @Operation(summary = "补件后重新评估")
    @SaCheckPermission("risk:review:supplement")
    @Log(title = "人工复审补件重评", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{reviewTaskId}/reassess")
    public R<RemoteRiskDecisionVo> reassess(@NotNull @PathVariable Long reviewTaskId,
                                            @RequestBody RemoteRiskDecisionBo request) {
        return R.ok(reviewService.reassessAsync(reviewTaskId, request, LoginHelper.getUserId(), LoginHelper.getUsername()));
    }

    /** 恢复同一最终结果的 Outbox，credit 也可按原业务键查询。 */
    @Operation(summary = "恢复人工最终结果投递")
    @SaCheckPermission("risk:review:query")
    @Log(title = "人工复审最终结果恢复", businessType = BusinessType.OTHER)
    @RepeatSubmit
    @PostMapping("/{reviewTaskId}/recover-result")
    public R<RiskDecisionVo> recoverResult(@NotNull @PathVariable Long reviewTaskId) {
        RiskDecision decision = reviewService.recoverFinalResult(reviewTaskId);
        return R.ok(decisionService.queryById(decision.getDecisionId()));
    }

    private RiskReviewTaskVo toTaskVo(com.folypay.risk.domain.RiskReviewTask task) {
        return reviewTaskService.queryById(task.getReviewTaskId());
    }

    private Long decisionId(Long reviewTaskId) {
        com.folypay.risk.domain.RiskReviewTask task = reviewTaskService.queryEntityById(reviewTaskId);
        return task == null ? null : task.getDecisionId();
    }
}
