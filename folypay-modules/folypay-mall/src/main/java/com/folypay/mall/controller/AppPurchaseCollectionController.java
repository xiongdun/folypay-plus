package com.folypay.mall.controller;

import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.purchase.domain.bo.CollectionDecisionBo;
import com.folypay.mall.purchase.domain.vo.CollectionVo;
import com.folypay.mall.purchase.domain.vo.RefundVo;
import com.folypay.mall.purchase.service.PurchaseCollectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 客户查看并确认本人全款线下收款与退款。 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/app/purchase-collections")
public class AppPurchaseCollectionController extends BaseController {

    private final PurchaseCollectionService collectionService;

    @GetMapping("/orders/{orderNo}/collections")
    public R<List<CollectionVo>> collections(@PathVariable String orderNo) {
        return R.ok(collectionService.listMine(orderNo));
    }

    @PostMapping("/orders/{orderNo}/collections/{collectionId}/decision")
    public R<CollectionVo> decideCollection(@PathVariable String orderNo, @PathVariable Long collectionId,
                                             @Validated @RequestBody CollectionDecisionBo bo) {
        return R.ok(collectionService.decideCollection(orderNo, collectionId, bo));
    }

    @GetMapping("/orders/{orderNo}/refunds")
    public R<List<RefundVo>> refunds(@PathVariable String orderNo) {
        return R.ok(collectionService.listRefundsMine(orderNo));
    }

    @PostMapping("/orders/{orderNo}/refunds/{refundId}/decision")
    public R<RefundVo> decideRefund(@PathVariable String orderNo, @PathVariable Long refundId,
                                    @Validated @RequestBody CollectionDecisionBo bo) {
        return R.ok(collectionService.decideRefund(orderNo, refundId, bo));
    }
}
