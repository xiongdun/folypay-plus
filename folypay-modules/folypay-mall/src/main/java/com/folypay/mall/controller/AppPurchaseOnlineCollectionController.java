package com.folypay.mall.controller;

import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.purchase.domain.bo.OnlineCollectionCreateBo;
import com.folypay.mall.purchase.domain.vo.CollectionVo;
import com.folypay.mall.purchase.service.PurchaseOnlineCollectionService;
import com.folypay.mall.purchase.service.PurchaseOnlineRefundService;
import com.folypay.mall.purchase.domain.vo.RefundVo;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 客户线上全款支付发起与主动恢复。 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/app/purchase-online-collections")
public class AppPurchaseOnlineCollectionController extends BaseController {

    private final PurchaseOnlineCollectionService onlineService;
    private final PurchaseOnlineRefundService onlineRefundService;

    @PostMapping("/orders/{orderNo}")
    public R<CollectionVo> create(@PathVariable String orderNo,
                                  @Validated @RequestBody OnlineCollectionCreateBo bo) {
        return R.ok(onlineService.create(orderNo, bo));
    }

    @PostMapping("/orders/{orderNo}/{collectionId}/recover")
    public R<CollectionVo> recover(@PathVariable String orderNo, @PathVariable Long collectionId) {
        return R.ok(onlineService.recover(orderNo, collectionId));
    }

    /** 仅显式开启本地 Mock 渠道时模拟渠道最终成功，不能用于正式渠道。 */
    @PostMapping("/orders/{orderNo}/{collectionId}/mock-success")
    public R<CollectionVo> mockSuccess(@PathVariable String orderNo, @PathVariable Long collectionId) {
        return R.ok(onlineService.mockSuccess(orderNo, collectionId));
    }

    /** 客户查询原线上退款单最终结果，不重复发起退款。 */
    @PostMapping("/orders/{orderNo}/refunds/{refundId}/recover")
    public R<RefundVo> recoverRefund(@PathVariable String orderNo, @PathVariable Long refundId) {
        return R.ok(onlineRefundService.recover(orderNo, refundId));
    }
}
