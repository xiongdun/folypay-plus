package com.folypay.mall.store.controller;

import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.purchase.domain.bo.OfflineCollectionRegisterBo;
import com.folypay.mall.purchase.domain.bo.OfflineRefundRegisterBo;
import com.folypay.mall.purchase.domain.vo.CollectionVo;
import com.folypay.mall.purchase.domain.vo.RefundVo;
import com.folypay.mall.purchase.service.PurchaseCollectionService;
import com.folypay.mall.purchase.service.PurchaseOnlineRefundService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 门店全款线下实收登记与线下退款登记。 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/store/workbench/purchase-collections")
public class StorePurchaseCollectionController extends BaseController {

    private final PurchaseCollectionService collectionService;
    private final PurchaseOnlineRefundService onlineRefundService;

    @PostMapping("/orders/{orderNo}/offline")
    public R<CollectionVo> registerOffline(@PathVariable String orderNo,
                                           @Validated @RequestBody OfflineCollectionRegisterBo bo) {
        return R.ok(collectionService.registerOffline(orderNo, bo));
    }

    @PostMapping("/orders/{orderNo}/collections/{collectionId}/refunds")
    public R<RefundVo> registerOfflineRefund(@PathVariable String orderNo, @PathVariable Long collectionId,
                                             @Validated @RequestBody OfflineRefundRegisterBo bo) {
        return R.ok(collectionService.registerOfflineRefund(orderNo, collectionId, bo));
    }

    /** 对线上成功全款登记渠道退款，最终结果以适配器/原退款单查询为准。 */
    @PostMapping("/orders/{orderNo}/online-refunds/{collectionId}")
    public R<RefundVo> registerOnlineRefund(@PathVariable String orderNo, @PathVariable Long collectionId,
                                            @Validated @RequestBody OfflineRefundRegisterBo bo) {
        return R.ok(onlineRefundService.register(orderNo, collectionId, bo));
    }
}
