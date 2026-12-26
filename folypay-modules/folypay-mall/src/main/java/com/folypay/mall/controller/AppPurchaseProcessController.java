package com.folypay.mall.controller;

import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.purchase.domain.bo.PurchaseProcessCreateBo;
import com.folypay.mall.purchase.domain.bo.PurchaseTargetUpdateBo;
import com.folypay.mall.purchase.domain.vo.PurchaseProcessVo;
import com.folypay.mall.purchase.domain.vo.VisitPassVo;
import com.folypay.mall.purchase.service.AppPurchaseProcessService;
import com.folypay.mall.purchase.service.AppPurchaseQueryService;
import com.folypay.mall.purchase.service.PurchaseCancellationService;
import com.folypay.mall.purchase.service.PurchaseProgressService;
import com.folypay.mall.purchase.domain.vo.PurchaseProgressVo;
import com.folypay.mall.purchase.domain.bo.PurchaseCancelBo;
import com.folypay.mall.purchase.domain.vo.PurchaseOrderCustomerVo;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

/**
 * 商城客户线上线下成交流程入口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/app/purchase-process")
public class AppPurchaseProcessController extends BaseController {

    private final AppPurchaseProcessService purchaseProcessService;
    private final AppPurchaseQueryService queryService;
    private final PurchaseCancellationService cancellationService;
    private final PurchaseProgressService progressService;

    /** 预约到店或到店购买建单/恢复。 */
    @PostMapping
    public R<PurchaseProcessVo> create(@Validated @RequestBody PurchaseProcessCreateBo bo) {
        return R.ok(purchaseProcessService.create(bo));
    }

    /** 查询本人流程。 */
    @GetMapping("/{processNo}")
    public R<PurchaseProcessVo> detail(@PathVariable String processNo) {
        return R.ok(purchaseProcessService.getMine(processNo));
    }

    /** 到店前更改目标门店或商品，旧到店凭证同时失效。 */
    @PutMapping("/{processNo}/target")
    public R<PurchaseProcessVo> changeTarget(@PathVariable String processNo,
                                             @Validated @RequestBody PurchaseTargetUpdateBo bo) {
        return R.ok(purchaseProcessService.changeTarget(processNo, bo));
    }

    /** 生成或替换一次性到店凭证；响应中的明文不可写日志。 */
    @PostMapping("/{processNo}/visit-pass")
    public R<VisitPassVo> generateVisitPass(@PathVariable String processNo) {
        return R.ok(purchaseProcessService.generateVisitPass(processNo));
    }

    /** 本人流程的订单尝试列表。 */
    @GetMapping("/{processNo}/orders")
    public R<List<PurchaseOrderCustomerVo>> orders(@PathVariable String processNo) {
        return R.ok(queryService.orders(processNo));
    }

    /** 客户取消流程中的一笔未成交订单尝试，资金未清时拒绝。 */
    @PostMapping("/{processNo}/orders/{orderNo}/cancel")
    public R<PurchaseProcessVo> cancelAttempt(@PathVariable String processNo, @PathVariable String orderNo,
                                              @Validated @RequestBody PurchaseCancelBo bo) {
        return R.ok(cancellationService.cancelAttempt(processNo, orderNo, bo));
    }

    /** 客户关闭已无成交和资金、授信义务的流程。 */
    @PostMapping("/{processNo}/close")
    public R<PurchaseProcessVo> close(@PathVariable String processNo,
                                      @Validated @RequestBody PurchaseCancelBo bo) {
        return R.ok(cancellationService.close(processNo, bo));
    }

    /** 流程详情统一进度与允许动作。 */
    @GetMapping("/{processNo}/progress")
    public R<PurchaseProgressVo> progress(@PathVariable String processNo) {
        return R.ok(progressService.progress(processNo));
    }

    /** 客户本人按原用信请求号重新发起放款处理中的订单。 */
    @PostMapping("/{processNo}/orders/{orderNo}/loan/retry")
    public R<PurchaseProgressVo> retryLoan(@PathVariable String processNo, @PathVariable String orderNo) {
        return R.ok(progressService.retryLoan(processNo, orderNo));
    }
}
