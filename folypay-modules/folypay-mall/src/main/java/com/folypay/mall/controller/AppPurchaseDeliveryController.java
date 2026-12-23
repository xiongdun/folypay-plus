package com.folypay.mall.controller;

import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.purchase.domain.bo.CollectionDecisionBo;
import com.folypay.mall.purchase.domain.vo.DeliveryVo;
import com.folypay.mall.purchase.service.PurchaseFulfillmentService;
import com.folypay.mall.purchase.service.AppPurchaseQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import java.util.List;

/** 客户本人确认收到商品或拒绝交付登记。 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/app/purchase-deliveries")
public class AppPurchaseDeliveryController extends BaseController {

    private final PurchaseFulfillmentService fulfillmentService;
    private final AppPurchaseQueryService queryService;

    @GetMapping("/orders/{orderNo}")
    public R<List<DeliveryVo>> deliveries(@PathVariable String orderNo) {
        return R.ok(queryService.deliveries(orderNo));
    }

    @PostMapping("/orders/{orderNo}/{deliveryId}/decision")
    public R<DeliveryVo> decide(@PathVariable String orderNo, @PathVariable Long deliveryId,
                                @Validated @RequestBody CollectionDecisionBo bo) {
        return R.ok(fulfillmentService.decide(orderNo, deliveryId, bo));
    }
}
