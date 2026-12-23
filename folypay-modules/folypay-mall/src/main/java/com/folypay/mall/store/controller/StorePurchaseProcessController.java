package com.folypay.mall.store.controller;

import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.purchase.domain.bo.StoreVisitVerifyBo;
import com.folypay.mall.purchase.domain.bo.PurchaseOrderCreateBo;
import com.folypay.mall.purchase.domain.bo.DeliveryRegisterBo;
import com.folypay.mall.purchase.domain.vo.DeliveryVo;
import com.folypay.mall.purchase.domain.vo.PurchaseOrderVo;
import com.folypay.mall.purchase.domain.vo.StoreVisitVo;
import com.folypay.mall.purchase.service.PurchaseOrderService;
import com.folypay.mall.purchase.service.PurchaseFulfillmentService;
import com.folypay.mall.purchase.service.StoreVisitService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 门店工作台接待客户的入口。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/store/workbench/purchase-processes")
public class StorePurchaseProcessController extends BaseController {

    private final StoreVisitService visitService;
    private final PurchaseOrderService orderService;
    private final PurchaseFulfillmentService fulfillmentService;
    private final com.folypay.mall.purchase.service.PurchaseProcessLifecycleService lifecycleService;
    private final com.folypay.mall.store.service.StoreAccessService accessService;

    /** 员工核验客户出示的一次性到店码。 */
    @PostMapping("/{processNo}/visit-passes/verify")
    public R<StoreVisitVo> verifyVisit(@PathVariable String processNo,
                                       @Validated @RequestBody StoreVisitVerifyBo bo) {
        return R.ok(visitService.verify(processNo, bo));
    }

    /** 同门店另一名员工接手流程，客户归属和到店事实不变。 */
    @PostMapping("/{processNo}/take-over/{requestId}")
    public R<Long> takeOver(@PathVariable String processNo, @PathVariable String requestId) {
        return R.ok(visitService.takeOver(processNo, requestId));
    }

    /** 员工从已到店流程为客户发起全款或分期订单。 */
    @PostMapping("/{processNo}/orders")
    public R<PurchaseOrderVo> createOrder(@PathVariable String processNo,
                                         @Validated @RequestBody PurchaseOrderCreateBo bo) {
        return R.ok(orderService.create(processNo, bo));
    }

    /** 员工登记手机或车辆交付，客户确认后才形成实际交付。 */
    @PostMapping("/{processNo}/orders/{orderNo}/deliveries")
    public R<DeliveryVo> registerDelivery(@PathVariable String processNo, @PathVariable String orderNo,
                                         @Validated @RequestBody DeliveryRegisterBo bo) {
        return R.ok(fulfillmentService.register(orderNo, bo));
    }

    /** 异常待处理流程仅登记补款或退货退款处置，不改变资金、交付或库存事实。 */
    @PostMapping("/{processNo}/exceptions/{orderNo}/dispositions")
    public R<Void> recordDisposition(@PathVariable String processNo, @PathVariable String orderNo,
                                     @RequestParam String type, @RequestParam String evidenceRef) {
        var session = accessService.require("store:delivery:create");
        lifecycleService.recordExceptionDisposition(processNo, orderNo, type, evidenceRef,
            session.storeId(), session.employeeId());
        return R.ok();
    }
}
