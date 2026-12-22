package com.folypay.mall.store.controller;

import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.purchase.domain.bo.OfflineCollectionRegisterBo;
import com.folypay.mall.purchase.domain.bo.OfflineRefundRegisterBo;
import com.folypay.mall.purchase.domain.vo.CollectionVo;
import com.folypay.mall.purchase.domain.vo.RefundVo;
import com.folypay.mall.purchase.service.PurchaseCollectionService;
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
}
