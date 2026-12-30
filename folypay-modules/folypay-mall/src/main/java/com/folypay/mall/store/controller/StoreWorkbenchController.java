package com.folypay.mall.store.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.folypay.common.core.domain.R;
import com.folypay.mall.store.service.StoreDeliveryService;
import com.folypay.mall.store.service.StoreEvidenceService;
import com.folypay.mall.store.service.StoreOrderService;
import com.folypay.mall.store.service.StoreUploadService;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.List;

/** 独立门店工作台 BFF，不复用后台或商城客户数据权限。 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/store/workbench")
@SaCheckLogin
public class StoreWorkbenchController {
    private final StoreOrderService orderService;
    private final StoreUploadService uploadService;
    private final StoreEvidenceService evidenceService;
    private final StoreDeliveryService deliveryService;
    private final com.folypay.mall.store.service.StoreAccessService accessService;
    private final com.folypay.mall.store.service.StoreCatalogService catalogService;
    private final com.folypay.mall.store.service.StorePickupService pickupService;
    private final com.folypay.mall.store.service.StoreAuditService auditService;
    private final com.folypay.mall.purchase.service.PurchaseCollectionService collectionService;
    private final com.folypay.mall.evidence.service.OrderEvidenceService orderEvidenceService;

    @GetMapping("/catalog")
    public R<StoreWorkbenchModels.CatalogResponse> catalog() {
        return R.ok(catalogService.catalog());
    }

    @GetMapping("/overview")
    public R<StoreWorkbenchModels.Overview> overview() {
        return R.ok(orderService.overview());
    }

    @GetMapping("/orders")
    public R<List<StoreWorkbenchModels.OrderSummary>> orders(@RequestParam(required = false) String status,
                                                              @RequestParam(required = false) String orderNo,
                                                              @RequestParam(defaultValue = "false") boolean pickupOnly,
                                                              @RequestParam(required = false) String customer,
                                                              @RequestParam(required = false)
                                                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime beginTime,
                                                              @RequestParam(required = false)
                                                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime) {
        return R.ok(orderService.listOrders(status, orderNo, pickupOnly, customer, beginTime, endTime));
    }

    @PostMapping("/orders")
    public R<StoreWorkbenchModels.OrderSummary> create(@RequestBody StoreWorkbenchModels.OrderCreateRequest request) {
        return R.ok(orderService.createOrder(request));
    }

    @GetMapping("/orders/{orderNo}")
    public R<StoreWorkbenchModels.OrderSummary> order(@PathVariable String orderNo) {
        return R.ok(orderService.getOrder(orderNo));
    }

    @GetMapping("/orders/{orderNo}/result")
    public R<StoreWorkbenchModels.AssistedResultResponse> result(@PathVariable String orderNo) {
        return R.ok(orderService.assistedResult(orderNo));
    }

    @PostMapping("/orders/{orderNo}/pickup")
    public R<StoreWorkbenchModels.DeliveryResponse> pickup(@PathVariable String orderNo,
                                                           @RequestBody StoreWorkbenchModels.PickupRequest request) {
        return R.ok(pickupService.confirmPickup(orderNo, request));
    }

    @GetMapping("/orders/{orderNo}/timeline")
    public R<StoreWorkbenchModels.TimelineResponse> timeline(@PathVariable String orderNo) {
        return R.ok(orderService.timeline(orderNo));
    }

    /** 当前门店订单的全款收款事实，用于代客订单详情与提车门禁核对。 */
    @GetMapping("/orders/{orderNo}/collections")
    public R<List<com.folypay.mall.purchase.domain.vo.CollectionVo>> collections(@PathVariable String orderNo) {
        return R.ok(collectionService.listForStore(orderNo));
    }

    @GetMapping("/orders/{orderNo}/upload-tickets/current")
    public R<StoreWorkbenchModels.TicketStatusResponse> currentTicket(@PathVariable String orderNo) {
        return R.ok(uploadService.currentTicket(orderNo));
    }

    @PostMapping("/orders/{orderNo}/upload-tickets")
    public R<StoreWorkbenchModels.TicketResponse> createTicket(@PathVariable String orderNo) {
        return R.ok(uploadService.createTicket(orderNo));
    }

    @DeleteMapping("/orders/{orderNo}/upload-tickets/current")
    public R<Void> revokeTickets(@PathVariable String orderNo) {
        uploadService.revokeTickets(orderNo);
        return R.ok();
    }

    @GetMapping("/orders/{orderNo}/evidence")
    public R<StoreWorkbenchModels.EvidenceResponse> evidence(@PathVariable String orderNo) {
        return R.ok(evidenceService.getEvidence(orderNo));
    }

    @PutMapping("/orders/{orderNo}/evidence")
    public R<StoreWorkbenchModels.EvidenceResponse> saveEvidence(@PathVariable String orderNo,
                                                                  @RequestBody StoreWorkbenchModels.EvidenceRequest request) {
        return R.ok(evidenceService.saveEvidence(orderNo, request, false));
    }

    @PostMapping("/orders/{orderNo}/evidence/corrections")
    public R<StoreWorkbenchModels.EvidenceResponse> correctEvidence(@PathVariable String orderNo,
                                                                     @RequestBody StoreWorkbenchModels.EvidenceRequest request) {
        return R.ok(evidenceService.saveEvidence(orderNo, request, true));
    }

    @GetMapping("/orders/{orderNo}/delivery/precheck")
    public R<StoreWorkbenchModels.PrecheckResponse> precheck(@PathVariable String orderNo) {
        return R.ok(evidenceService.precheck(orderNo));
    }

    /** 订单影像证据分类目录，仅允许查看当前门店订单并记录访问日志。 */
    @GetMapping("/orders/{orderNo}/evidence-assets")
    public R<com.folypay.mall.evidence.domain.vo.OrderEvidenceCatalogVo> evidenceAssets(
        @PathVariable String orderNo) {
        return R.ok(orderEvidenceService.storeCatalog(orderNo));
    }

    @PostMapping("/orders/{orderNo}/delivery")
    public R<StoreWorkbenchModels.DeliveryResponse> deliver(@PathVariable String orderNo,
                                                             @RequestBody StoreWorkbenchModels.DeliveryCommand command) {
        return R.ok(deliveryService.confirm(orderNo, command));
    }

    @GetMapping("/orders/{orderNo}/delivery")
    public R<StoreWorkbenchModels.DeliveryResponse> delivery(@PathVariable String orderNo,
                                                              @RequestParam String deliveryRequestId) {
        return R.ok(deliveryService.get(orderNo, deliveryRequestId));
    }

    @PostMapping("/orders/{orderNo}/delivery/recover")
    public R<StoreWorkbenchModels.DeliveryResponse> recover(@PathVariable String orderNo,
                                                             @RequestParam String deliveryRequestId) {
        return R.ok(deliveryService.recover(orderNo, deliveryRequestId));
    }

    @GetMapping("/orders/{orderNo}/audit")
    public R<List<StoreWorkbenchModels.AuditEntry>> audit(@PathVariable String orderNo) {
        com.folypay.mall.store.service.StoreSession session = accessService.require("store:audit:list");
        var order = orderService.requireOrder(orderNo, session.storeId());
        return R.ok(auditService.history(order.getOrderId(), session.storeId()));
    }
}
