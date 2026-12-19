package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.bo.AppIdentityVerificationStartBo;
import com.folypay.mall.domain.bo.AppInstallmentConsentRevokeBo;
import com.folypay.mall.domain.bo.AppInstallmentContractReviseBo;
import com.folypay.mall.domain.bo.AppInstallmentContractSignBo;
import com.folypay.mall.domain.bo.AppInstallmentDraftSaveBo;
import com.folypay.mall.domain.bo.AppInstallmentPlanConfirmBo;
import com.folypay.mall.domain.bo.AppInstallmentSubmitBo;
import com.folypay.mall.domain.bo.AppInstallmentSupplementSubmitBo;
import com.folypay.mall.domain.vo.AppContractContentVo;
import com.folypay.mall.domain.vo.AppIdentityVerificationVo;
import com.folypay.mall.domain.vo.AppInstallmentActionVo;
import com.folypay.mall.domain.vo.AppInstallmentDraftVo;
import com.folypay.mall.domain.vo.AppInstallmentJourneyVo;
import com.folypay.mall.domain.vo.AppInstallmentListItemVo;
import com.folypay.mall.domain.vo.AppInstallmentSubmissionVo;
import com.folypay.mall.domain.vo.AppRepayPlanVo;
import com.folypay.mall.service.IAppInstallmentDraftService;
import com.folypay.mall.service.IAppInstallmentJourneyService;
import com.folypay.mall.service.IAppInstallmentSubmissionService;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
 * 商城客户分期旅程接口(全部需要商城客户登录)。
 * 经网关/mall前缀访问,不加入匿名白名单;订单和客户身份由服务端登录上下文强制校验。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Validated
@SaCheckLogin
@RequiredArgsConstructor
@RestController
@RequestMapping("/app/installment")
public class AppInstallmentJourneyController extends BaseController {

    private final IAppInstallmentJourneyService journeyService;
    private final IAppInstallmentDraftService draftService;
    private final IAppInstallmentSubmissionService submissionService;

    /** 分页查询本人的分期订单,不混入现金订单。 */
    @GetMapping("/list")
    public R<PageResult<AppInstallmentListItemVo>> list(PageQuery pageQuery) {
        return R.ok(journeyService.queryMyPage(pageQuery));
    }

    /** 查询本人订单的服务端旅程投影。 */
    @GetMapping("/{orderNo}/journey")
    public R<AppInstallmentJourneyVo> journey(@PathVariable @NotBlank @Size(max = 32) String orderNo) {
        return R.ok(journeyService.getJourney(orderNo));
    }

    /** 查询本人订单的全部分步草稿。 */
    @GetMapping("/{orderNo}/drafts")
    public R<List<AppInstallmentDraftVo>> drafts(@PathVariable @NotBlank @Size(max = 32) String orderNo) {
        return R.ok(draftService.list(orderNo));
    }

    /** 查询本人订单的一个分步草稿。 */
    @GetMapping("/{orderNo}/drafts/{section}")
    public R<AppInstallmentDraftVo> draft(@PathVariable @NotBlank @Size(max = 32) String orderNo,
                                          @PathVariable @NotBlank @Size(max = 32) String section) {
        return R.ok(draftService.get(orderNo, section));
    }

    /** 按乐观锁版本保存本人订单的一个分步草稿。 */
    @PutMapping("/{orderNo}/drafts/{section}")
    public R<AppInstallmentDraftVo> saveDraft(@PathVariable @NotBlank @Size(max = 32) String orderNo,
                                              @PathVariable @NotBlank @Size(max = 32) String section,
                                              @Validated @RequestBody AppInstallmentDraftSaveBo bo) {
        return R.ok(draftService.save(orderNo, section, bo));
    }

    /** 按订单号和requestId幂等补全原授信申请,不创建第二份申请。 */
    @PostMapping("/{orderNo}/submit")
    public R<AppInstallmentSubmissionVo> submit(@PathVariable @NotBlank @Size(max = 32) String orderNo,
                                                @Validated @RequestBody AppInstallmentSubmitBo bo) {
        return R.ok(submissionService.submit(orderNo, bo));
    }

    /** 发起或按原请求号恢复身份验证。 */
    @PostMapping("/{orderNo}/identity/start")
    public R<AppIdentityVerificationVo> startIdentity(@PathVariable @NotBlank @Size(max = 32) String orderNo,
                                                      @Validated @RequestBody AppIdentityVerificationStartBo bo) {
        return R.ok(journeyService.startIdentity(orderNo, bo));
    }

    /** 查询身份验证当前状态,不主动调用供应商。 */
    @GetMapping("/{orderNo}/identity/{verificationRequestId}")
    public R<AppIdentityVerificationVo> getIdentity(
        @PathVariable @NotBlank @Size(max = 32) String orderNo,
        @PathVariable @NotBlank @Size(max = 64) String verificationRequestId) {
        return R.ok(journeyService.getIdentity(orderNo, verificationRequestId));
    }

    /** 按原请求号向供应商查单恢复身份验证。 */
    @PostMapping("/{orderNo}/identity/{verificationRequestId}/recover")
    public R<AppIdentityVerificationVo> recoverIdentity(
        @PathVariable @NotBlank @Size(max = 32) String orderNo,
        @PathVariable @NotBlank @Size(max = 64) String verificationRequestId) {
        return R.ok(journeyService.recoverIdentity(orderNo, verificationRequestId));
    }

    /** 提交当前风险补件并关联原申请重评。 */
    @PostMapping("/{orderNo}/supplement/submit")
    public R<AppInstallmentActionVo> submitSupplement(
        @PathVariable @NotBlank @Size(max = 32) String orderNo,
        @Validated @RequestBody AppInstallmentSupplementSubmitBo bo) {
        return R.ok(journeyService.submitSupplement(orderNo, bo));
    }

    /** 按原requestId只读恢复补件及重评状态。 */
    @GetMapping("/{orderNo}/supplement/{requestId}")
    public R<AppInstallmentActionVo> getSupplement(
        @PathVariable @NotBlank @Size(max = 32) String orderNo,
        @PathVariable @NotBlank @Size(max = 64) String requestId) {
        return R.ok(journeyService.getSupplement(orderNo, requestId));
    }

    /** 幂等确认本人订单的方案版本。 */
    @PostMapping("/{orderNo}/plan/confirm")
    public R<AppInstallmentActionVo> confirmPlan(@PathVariable @NotBlank @Size(max = 32) String orderNo,
                                                 @Validated @RequestBody AppInstallmentPlanConfirmBo bo) {
        return R.ok(journeyService.confirmPlan(orderNo, bo));
    }

    /** 幂等签署本人订单的合同版本。 */
    @PostMapping("/{orderNo}/contract/sign")
    public R<AppInstallmentActionVo> signContract(@PathVariable @NotBlank @Size(max = 32) String orderNo,
                                                  @Validated @RequestBody AppInstallmentContractSignBo bo) {
        return R.ok(journeyService.signContract(orderNo, bo));
    }

    /** 已签合同追加受控修订版本,不覆盖历史签署事实。 */
    @PostMapping("/{orderNo}/contract/revise")
    public R<AppInstallmentActionVo> reviseContract(@PathVariable @NotBlank @Size(max = 32) String orderNo,
                                                    @Validated @RequestBody AppInstallmentContractReviseBo bo) {
        return R.ok(journeyService.reviseContract(orderNo, bo));
    }

    /** 幂等撤回本人订单指定类型授权,后续采集以credit最新授权为准。 */
    @PostMapping("/{orderNo}/consents/revoke")
    public R<AppInstallmentActionVo> revokeConsent(@PathVariable @NotBlank @Size(max = 32) String orderNo,
                                                   @Validated @RequestBody AppInstallmentConsentRevokeBo bo) {
        return R.ok(journeyService.revokeConsent(orderNo, bo));
    }

    /** 查询本人订单的真实借据和还款计划。 */
    @GetMapping("/{orderNo}/repayment-plan")
    public R<AppRepayPlanVo> repaymentPlan(@PathVariable @NotBlank @Size(max = 32) String orderNo) {
        return R.ok(journeyService.getRepaymentPlan(orderNo));
    }

    /** 查询本人合同受控引用;仅在temporary=true时请求短期HTTPS下载地址。 */
    @GetMapping("/{orderNo}/contract/{contractId}/{contractVersion}")
    public R<AppContractContentVo> contractContent(
        @PathVariable @NotBlank @Size(max = 32) String orderNo,
        @PathVariable @NotNull Long contractId,
        @PathVariable @NotNull @Min(1) Integer contractVersion,
        @RequestParam(defaultValue = "false") boolean temporary) {
        return R.ok(journeyService.getContractContent(orderNo, contractId, contractVersion, temporary));
    }
}
