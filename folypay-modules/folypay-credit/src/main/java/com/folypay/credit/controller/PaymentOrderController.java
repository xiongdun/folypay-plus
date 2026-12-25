package com.folypay.credit.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.service.CreditPaymentAdminService;
import com.folypay.credit.admin.support.CreditAdminActor;
import com.folypay.credit.domain.vo.CreditPaymentAttemptVo;
import com.folypay.credit.domain.vo.CreditPaymentEventVo;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.service.PaymentMonitoringService;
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

import java.util.List;
import java.util.Map;

/** 运营支付交易只读查询与安全的原交易恢复，不提供“强制成功”操作。 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/payment/order")
public class PaymentOrderController {

    private final IPaymentApplicationService paymentApplicationService;
    private final PaymentMonitoringService monitoringService;
    private final CreditPaymentAdminService paymentAdminService;

    @SaCheckPermission("credit:payment:order:list")
    @GetMapping("/list")
    public R<PageResult<CreditPaymentOrderVo>> list(@RequestParam(required = false) String paymentType,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) String businessNo,
                                                    PageQuery pageQuery) {
        return R.ok(paymentApplicationService.queryPage(paymentType, status, businessNo, pageQuery));
    }

    @SaCheckPermission("credit:payment:order:query")
    @GetMapping("/{paymentOrderId}")
    public R<CreditPaymentOrderVo> getInfo(@PathVariable Long paymentOrderId) {
        return R.ok(paymentApplicationService.getById(paymentOrderId));
    }

    @SaCheckPermission("credit:payment:order:query")
    @GetMapping("/{paymentOrderId}/attempts")
    public R<List<CreditPaymentAttemptVo>> attempts(@PathVariable Long paymentOrderId) {
        return R.ok(paymentApplicationService.listAttempts(paymentOrderId));
    }

    @SaCheckPermission("credit:payment:order:query")
    @GetMapping("/{paymentOrderId}/events")
    public R<List<CreditPaymentEventVo>> events(@PathVariable Long paymentOrderId) {
        return R.ok(paymentApplicationService.listEvents(paymentOrderId));
    }

    /** 按原交易查单，不重发资金请求。 */
    @SaCheckPermission("credit:payment:order:recover")
    @Log(title = "支付原交易查单恢复", businessType = BusinessType.UPDATE)
    @PostMapping("/{paymentOrderId}/recover")
    public R<CreditPaymentOrderVo> recover(@PathVariable Long paymentOrderId) {
        return R.ok(paymentApplicationService.recover(paymentOrderId));
    }

    /** 刷新支付页/SPEI指令/OXXO参考号，不重发资金请求。 */
    @SaCheckPermission("credit:payment:order:instruction")
    @Log(title = "支付指令刷新", businessType = BusinessType.UPDATE)
    @PostMapping("/{paymentOrderId}/instruction")
    public R<CreditPaymentOrderVo> instruction(@PathVariable Long paymentOrderId) {
        return R.ok(paymentApplicationService.refreshInstruction(paymentOrderId));
    }

    /** 仅重试渠道最终成功交易的本地账务/核销联动。 */
    @SaCheckPermission("credit:payment:order:retry-posting")
    @Log(title = "支付本地联动重试", businessType = BusinessType.UPDATE)
    @PostMapping("/{paymentOrderId}/retry-posting")
    public R<CreditPaymentOrderVo> retryPosting(@PathVariable Long paymentOrderId) {
        return R.ok(paymentApplicationService.retryLocalPosting(paymentOrderId));
    }

    /** 对历史入账未完成还款支付记录人工核对结论，只解除客户端阻塞，不改账务事实。 */
    @SaCheckPermission("credit:payment:recon:review")
    @Log(title = "还款支付人工核对解除阻塞", businessType = BusinessType.UPDATE)
    @PostMapping("/{paymentOrderId}/manual-review")
    public R<CreditCommandReceiptVo> manualReview(@PathVariable Long paymentOrderId,
                                                   @Valid @RequestBody CreditAdminCommandBo bo) {
        return R.ok(paymentAdminService.manualReview(paymentOrderId, bo, CreditAdminActor.current()));
    }

    @SaCheckPermission("credit:payment:order:list")
    @GetMapping("/monitoring")
    public R<Map<String, Object>> monitoring() {
        return R.ok(monitoringService.scan());
    }

    @SaCheckPermission("credit:payment:order:list")
    @GetMapping("/manual-queue")
    public R<List<CreditPaymentOrderVo>> manualQueue() {
        return R.ok(monitoringService.manualQueue());
    }
}
