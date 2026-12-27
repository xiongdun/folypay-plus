package com.folypay.mall.purchase.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallCollectionOrder;
import com.folypay.mall.purchase.domain.MallOrderDelivery;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.domain.vo.PurchaseOrderVo;
import com.folypay.mall.purchase.domain.vo.PurchaseProgressVo;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.service.IMallOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 流程详情统一进度。只读取当前有效订单和一次授信状态，不缓存可授权结果。
 */
@Service
@RequiredArgsConstructor
public class PurchaseProgressService {

    private final MallPurchaseProcessMapper processMapper;
    private final MallOrderMapper orderMapper;
    private final MallCollectionOrderMapper collectionMapper;
    private final MallOrderDeliveryMapper deliveryMapper;
    private final MallCreditService mallCreditService;
    private final IMallOrderService orderService;

    public PurchaseProgressVo progress(String processNo) {
        MallPurchaseProcess process = processMapper.lambda()
            .eq(MallPurchaseProcess::getProcessNo, processNo).one();
        PurchaseProgressVo vo = new PurchaseProgressVo();
        if (process == null) {
            return vo;
        }
        vo.setProcessNo(processNo);
        vo.setLifecycleStatus(process.getLifecycleStatus());
        vo.setStage(process.getCurrentStage());
        List<MallOrder> orders = orderMapper.lambda().eq(MallOrder::getPurchaseProcessId, process.getProcessId())
            .orderByDesc(MallOrder::getOrderId).list();
        orders.forEach(orderService::reconcileSettlement);
        vo.setOrders(orders.stream().map(o -> toOrderVo(o, processNo)).toList());
        if ("WON".equals(process.getLifecycleStatus())) {
            vo.setNextAction("COMPLETED");
            return vo;
        }
        if ("CLOSED".equals(process.getLifecycleStatus())) {
            vo.setNextAction("CLOSED");
            return vo;
        }
        if ("INTENT".equals(process.getCurrentStage())) {
            vo.setNextAction("GENERATE_VISIT_PASS");
            vo.setAllowedActions(List.of("CHANGE_TARGET", "GENERATE_VISIT_PASS", "CLOSE"));
            return vo;
        }
        if (vo.getOrders().stream().noneMatch(o -> !isTerminalAttempt(o.getStatus()))) {
            vo.setNextAction("WAIT_STAFF_ORDER");
            vo.setAllowedActions(List.of("CLOSE"));
            return vo;
        }
        PurchaseOrderVo order = vo.getOrders().stream().filter(o -> !isTerminalAttempt(o.getStatus()))
            .findFirst().orElse(vo.getOrders().getFirst());
        if (order == null) {
            vo.setNextAction("WAIT_STAFF_ORDER");
            return vo;
        }
        MallOrder stored = orderMapper.selectById(order.getOrderId());
        List<MallCollectionOrder> collections = collectionMapper.lambda()
            .eq(MallCollectionOrder::getOrderId, order.getOrderId()).list();
        MallOrderDelivery delivery = deliveryMapper.lambda()
            .eq(MallOrderDelivery::getOrderId, order.getOrderId()).orderByDesc(MallOrderDelivery::getDeliveryId)
            .list().stream().findFirst().orElse(null);
        if (delivery != null && "WAIT_CUSTOMER_CONFIRM".equals(delivery.getStatus())) {
            vo.setPendingDeliveryId(delivery.getDeliveryId());
            vo.setNextAction("CONFIRM_DELIVERY");
            vo.setAllowedActions(List.of("CONFIRM_DELIVERY", "REJECT_DELIVERY"));
            return vo;
        }
        if (delivery != null && "CONFIRMED".equals(delivery.getStatus()) && "DISBURSING".equals(order.getStatus())) {
            vo.setNextAction("WAIT_LOAN_RESULT");
            vo.setAllowedActions(List.of("RETRY_LOAN"));
            return vo;
        }
        if (delivery != null && "CONFIRMED".equals(delivery.getStatus())
            && "LOAN_REJECTED".equals(order.getStatus())) {
            vo.setNextAction("EXCEPTION_REVIEW");
            return vo;
        }
        if (PayTypeEnum.FULL.getCode().equals(order.getPayType())) {
            MallCollectionOrder success = collections.stream().filter(c -> "SUCCESS".equals(c.getStatus()))
                .findFirst().orElse(null);
            if (success != null) {
                vo.setNextAction("WAIT_STAFF_DELIVERY");
                return vo;
            }
            MallCollectionOrder pending = collections.stream().filter(c -> "WAIT_CONFIRM".equals(c.getStatus()))
                .findFirst().orElse(null);
            if (pending != null) {
                vo.setPendingCollectionId(pending.getCollectionId());
                vo.setNextAction("CONFIRM_COLLECTION");
                vo.setAllowedActions(List.of("CONFIRM_COLLECTION", "REJECT_COLLECTION"));
                return vo;
            }
            boolean onlineOpen = collections.stream().anyMatch(c -> "ONLINE".equals(c.getSourceType())
                && List.of("CREATED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING").contains(c.getStatus()));
            vo.setNextAction(onlineOpen ? "QUERY_PAYMENT" : "WAIT_STAFF_OR_PAY_ONLINE");
            vo.setAllowedActions(onlineOpen ? List.of("RECOVER_PAYMENT") : List.of("PAY_ONLINE", "CANCEL_ATTEMPT"));
            return vo;
        }
        RemoteCreditGrantStateVo credit = stored == null ? null
            : mallCreditService.getCreditGrantState(stored.getOrderNo(), process.getCustomerUserId());
        if (credit != null) {
            vo.setCreditNextStep(credit.getNextStep());
            switch (credit.getNextStep() == null ? "UNKNOWN" : credit.getNextStep()) {
                case "IDENTITY" -> {
                    vo.setNextAction("COMPLETE_IDENTITY");
                    vo.setAllowedActions(List.of("START_IDENTITY", "QUERY_IDENTITY"));
                }
                case "SUBMIT" -> {
                    vo.setNextAction("SUBMIT_APPLICATION");
                    vo.setAllowedActions(List.of("SAVE_DRAFT", "SUBMIT_APPLICATION"));
                }
                case "CONFIRM" -> {
                    vo.setNextAction("CONFIRM_OFFER");
                    vo.setAllowedActions(List.of("CONFIRM_OFFER"));
                }
                case "SIGN" -> {
                    vo.setNextAction("SIGN_CONTRACT");
                    vo.setAllowedActions(List.of("SIGN_CONTRACT"));
                }
                case "DOWNLOAD_CONTRACT", "DOWN_PAYMENT" -> {
                    vo.setNextAction("PAY_DOWN_PAYMENT");
                    vo.setAllowedActions(List.of("PAY_DOWN_PAYMENT", "CANCEL_ATTEMPT"));
                }
                case "DELIVERY" -> {
                    vo.setNextAction("WAIT_STAFF_DELIVERY");
                    vo.setAllowedActions(List.of());
                }
                case "REJECTED", "OFFER_UNAVAILABLE" -> {
                    if (Boolean.TRUE.equals(credit.getCanRenew())) {
                        vo.setNextAction("RENEW_OFFER");
                        vo.setAllowedActions(List.of("RENEW_OFFER"));
                    } else {
                        vo.setNextAction("CANCEL_AND_CHOOSE_OTHER");
                        vo.setAllowedActions(List.of("CANCEL_ATTEMPT"));
                    }
                }
                default -> vo.setNextAction("WAIT_CREDIT_RESULT");
            }
        } else {
            vo.setNextAction("WAIT_CREDIT_DRAFT");
        }
        return vo;
    }

    /** 客户本人对放款处理中的订单按原用信请求号重新发起对账，不生成新的用信请求。 */
    public PurchaseProgressVo retryLoan(String processNo, String orderNo) {
        MallPurchaseProcess process = processMapper.lambda()
            .eq(MallPurchaseProcess::getProcessNo, processNo).one();
        if (process == null || !currentUserId().equals(process.getCustomerUserId())) {
            throw new ServiceException("流程不存在");
        }
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || !process.getProcessId().equals(order.getPurchaseProcessId())) {
            throw new ServiceException("流程订单不存在");
        }
        if (!"DISBURSING".equals(order.getStatus())) {
            throw new ServiceException("当前订单状态无需重新发起放款");
        }
        if (!Boolean.TRUE.equals(orderService.reconcileLoan(order.getOrderId()))) {
            throw new ServiceException("重新发起放款失败，请稍后重试");
        }
        return progress(processNo);
    }

    Long currentUserId() {
        return LoginHelper.getUserId();
    }

    private boolean isTerminalAttempt(String status) {
        return List.of("CANCELLED", "COMPLETED", "CREDIT_REJECTED", "LOAN_REJECTED", "REPAYING").contains(status);
    }

    private PurchaseOrderVo toOrderVo(MallOrder order, String processNo) {
        PurchaseOrderVo vo = new PurchaseOrderVo();
        vo.setOrderId(order.getOrderId());
        vo.setOrderNo(order.getOrderNo());
        vo.setProcessNo(processNo);
        vo.setPurchaseProcessId(order.getPurchaseProcessId());
        vo.setCustomerUserId(order.getUserId());
        vo.setStoreId(order.getStoreId());
        vo.setEmployeeId(order.getEmployeeId());
        vo.setPayType(order.getPayType());
        vo.setStatus(order.getStatus());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setDownPayment(order.getDownPayment());
        vo.setInstallmentAmount(order.getInstallmentAmount());
        vo.setInstallmentTerm(order.getInstallmentTerm());
        vo.setCreditApplyNo(order.getCreditApplyNo());
        vo.setLoanResultMessage(order.getLoanResultMessage());
        return vo;
    }
}
