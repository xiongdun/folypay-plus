package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.credit.domain.bo.PaymentReconCommandBo;
import com.folypay.credit.domain.bo.PaymentReconcileBo;
import com.folypay.credit.domain.vo.CreditPaymentReconActionVo;
import com.folypay.credit.domain.vo.CreditPaymentReconBatchVo;
import com.folypay.credit.domain.vo.CreditPaymentReconDiffVo;
import com.folypay.credit.service.IPaymentReconciliationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** 对账批次/差异查询与授权操作；不存在强制成功或直接篡改账务表的接口。 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/payment/recon")
public class PaymentReconciliationController {

    private final IPaymentReconciliationService reconciliationService;

    @SaCheckPermission("credit:payment:recon:run")
    @Log(title = "支付每日对账", businessType = BusinessType.OTHER)
    @PostMapping("/run")
    public R<CreditPaymentReconBatchVo> run(@Valid @RequestBody PaymentReconcileBo bo) {
        return R.ok(reconciliationService.reconcile(bo.getChannel(), bo.getMerchantId(), bo.getBusinessDate(),
            bo.getTimezone(), bo.getPaymentType()));
    }

    @SaCheckPermission("credit:payment:recon:list")
    @GetMapping("/batches")
    public R<PageResult<CreditPaymentReconBatchVo>> batches(@RequestParam(required = false) String status,
                                                            PageQuery pageQuery) {
        return R.ok(reconciliationService.queryBatches(status, pageQuery));
    }

    @SaCheckPermission("credit:payment:recon:list")
    @GetMapping("/batches/{batchId}/diffs")
    public R<List<CreditPaymentReconDiffVo>> diffs(@PathVariable Long batchId,
                                                    @RequestParam(required = false) String status) {
        return R.ok(reconciliationService.listDiffs(batchId, status));
    }

    @SaCheckPermission("credit:payment:recon:list")
    @GetMapping("/diffs")
    public R<List<CreditPaymentReconDiffVo>> pendingDiffs(@RequestParam(required = false) String status) {
        return R.ok(reconciliationService.listDiffs(null, status));
    }

    @SaCheckPermission("credit:payment:recon:list")
    @GetMapping("/diffs/{diffId}/actions")
    public R<List<CreditPaymentReconActionVo>> actions(@PathVariable Long diffId) {
        return R.ok(reconciliationService.listActions(diffId));
    }

    /** 授权运营/财务提交受控恢复申请，只允许证据完整的渠道成功/本地未入账差异。 */
    @SaCheckPermission("credit:payment:recon:recovery:request")
    @Log(title = "支付差异恢复申请", businessType = BusinessType.UPDATE)
    @PostMapping("/diffs/{diffId}/recovery/request")
    public R<CreditPaymentReconDiffVo> requestRecovery(@PathVariable Long diffId,
                                                        @Valid @RequestBody PaymentReconCommandBo bo) {
        return R.ok(reconciliationService.requestRecovery(diffId, bo.getRequestId(), operator()));
    }

    /** 第二位授权人员复核批准或拒绝；批准执行复用原支付交易恢复。 */
    @SaCheckPermission("credit:payment:recon:recovery:approve")
    @Log(title = "支付差异恢复复核", businessType = BusinessType.UPDATE)
    @PostMapping("/diffs/{diffId}/recovery/review")
    public R<CreditPaymentReconDiffVo> reviewRecovery(@PathVariable Long diffId,
                                                       @Valid @RequestBody PaymentReconCommandBo bo) {
        if (bo.getApproved() == null) {
            throw new ServiceException("复核结论不能为空");
        }
        return R.ok(reconciliationService.reviewRecovery(diffId, bo.getRequestId(), operator(),
            bo.getApproved(), bo.getNote()));
    }

    /** 授权人工核对仅记录结论与审计，不直接修改账务表。 */
    @SaCheckPermission("credit:payment:recon:review")
    @Log(title = "支付差异人工核对", businessType = BusinessType.UPDATE)
    @PostMapping("/diffs/{diffId}/resolve")
    public R<CreditPaymentReconDiffVo> resolve(@PathVariable Long diffId,
                                                @Valid @RequestBody PaymentReconCommandBo bo) {
        return R.ok(reconciliationService.resolveManually(diffId, bo.getRequestId(), operator(), bo.getNote()));
    }

    private String operator() {
        String name = LoginHelper.getUsername();
        return StringUtils.blankToDefault(name, String.valueOf(LoginHelper.getUserId()));
    }
}
