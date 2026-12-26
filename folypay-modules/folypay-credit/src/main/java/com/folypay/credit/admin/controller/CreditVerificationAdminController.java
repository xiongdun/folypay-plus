package com.folypay.credit.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.folypay.credit.domain.CreditRiskStepUp;
import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
import com.folypay.credit.mapper.CreditRiskStepUpMapper;
import com.folypay.credit.service.CreditRiskStepUpService;
import com.folypay.credit.service.IIdentityVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 信贷风险加验状态、人工复核与取消管理接口。 */
@Tag(name = "信贷加验管理")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/verification")
public class CreditVerificationAdminController extends BaseController {

    private final CreditRiskStepUpService stepUpService;
    private final CreditIdentityVerificationMapper verificationMapper;
    private final IIdentityVerificationService identityVerificationService;
    private final CreditRiskStepUpMapper stepUpMapper;

    @Operation(summary = "查询风险加验指令列表")
    @SaCheckPermission("credit:verification:list")
    @GetMapping("/list")
    public R<List<CreditRiskStepUp>> list(@RequestParam(required = false) Long customerId,
                                          @RequestParam(required = false) String status) {
        return R.ok(stepUpService.listForAdmin(customerId, status));
    }

    @Operation(summary = "查询申请加验与身份验证历史")
    @SaCheckPermission("credit:verification:query")
    @GetMapping("/apply/{applyId}")
    public R<Map<String, Object>> byApply(@PathVariable Long applyId,
                                          @RequestParam(required = false) String mallOrderNo,
                                          @RequestParam(required = false) String creditApplyNo,
                                          @RequestParam(required = false) Long customerId) {
        List<CreditRiskStepUp> stepUps = stepUpService.listByApply(applyId);
        List<RemoteIdentityVerificationVo> history = mallOrderNo == null || creditApplyNo == null || customerId == null
            ? List.of() : identityVerificationService.listHistory(mallOrderNo, creditApplyNo, customerId);
        return R.ok(Map.of("stepUps", stepUps, "verifications", history));
    }

    @Operation(summary = "按加验指令发起身份验证")
    @SaCheckPermission("credit:verification:start")
    @Log(title = "发起风险加验", businessType = BusinessType.INSERT)
    @PostMapping("/{stepUpId}/start")
    public R<RemoteIdentityVerificationVo> start(@PathVariable Long stepUpId,
                                                 @RequestBody RemoteIdentityVerificationBo request) {
        CreditRiskStepUp stepUp = stepUpMapper.selectById(stepUpId);
        if (stepUp == null) {
            throw new ServiceException("加验指令不存在");
        }
        request.setStepUpId(stepUpId);
        if (request.getDecisionId() == null) {
            request.setDecisionId(stepUp.getDecisionId());
        }
        if (request.getCustomerId() == null) {
            request.setCustomerId(stepUp.getCustomerId());
        }
        if (StringUtils.isBlank(request.getVerificationType())) {
            request.setVerificationType(stepUp.getVerificationType());
        }
        return R.ok(identityVerificationService.start(request));
    }

    @Operation(summary = "人工复核等待处理的加验验证")
    @SaCheckPermission("credit:verification:review")
    @Log(title = "加验人工复核", businessType = BusinessType.GRANT)
    @PostMapping("/{stepUpId}/review")
    public R<RemoteIdentityVerificationVo> review(@PathVariable Long stepUpId,
                                                  @RequestBody Map<String, Object> body) {
        boolean approved = Boolean.TRUE.equals(body.get("approved"))
            || "true".equalsIgnoreCase(String.valueOf(body.get("approved")));
        String reviewer = String.valueOf(body.getOrDefault("reviewer", CreditAdminActor.current()));
        String reason = String.valueOf(body.getOrDefault("reason", ""));
        CreditIdentityVerification verification = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getStepUpId, stepUpId)
            .eq(CreditIdentityVerification::getValidFlag, "Y")
            .orderByDesc(CreditIdentityVerification::getVerificationId)
            .last("limit 1")
            .one();
        if (verification == null) {
            throw new com.folypay.common.core.exception.ServiceException("加验指令尚未关联身份验证请求");
        }
        return R.ok(identityVerificationService.reviewManual(verification.getMallOrderNo(),
            verification.getCreditApplyNo(), verification.getCustomerId(),
            verification.getVerificationRequestId(), approved, reviewer, reason));
    }

    @Operation(summary = "取消未完成的风险加验")
    @SaCheckPermission("credit:verification:cancel")
    @Log(title = "取消风险加验", businessType = BusinessType.UPDATE)
    @PostMapping("/{stepUpId}/cancel")
    public R<CreditRiskStepUp> cancel(@PathVariable Long stepUpId,
                                      @RequestBody(required = false) Map<String, Object> body) {
        String operator = body == null ? CreditAdminActor.current()
            : String.valueOf(body.getOrDefault("operator", CreditAdminActor.current()));
        String reason = body == null ? "" : String.valueOf(body.getOrDefault("reason", ""));
        return R.ok(stepUpService.cancel(stepUpId, operator, reason));
    }
}
