package com.folypay.credit.admin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.core.payment.PaymentPrivacy;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 支付运营受控命令。人工核对只解除客户端阻塞，不修改渠道结果、本地入账状态或任何账务事实。
 */
@Service
@RequiredArgsConstructor
public class CreditPaymentAdminService {

    public static final String MANUAL_REVIEW_COMMAND = "PAYMENT_MANUAL_REVIEW";
    public static final String MANUAL_REVIEW_NONE = "NONE";
    public static final String MANUAL_REVIEW_RESOLVED = "RESOLVED";
    private static final Set<String> POSTING_INCOMPLETE = Set.of("PENDING", "PROCESSING", "FAILED");

    private final CreditPaymentOrderMapper paymentOrderMapper;
    private final CreditAdminCommandExecutor commandExecutor;

    /**
     * 对渠道最终成功但本地入账未完成的还款支付记录人工核对结论；不写还款计划、额度、借据或申请。
     */
    public CreditCommandReceiptVo manualReview(Long paymentOrderId, CreditAdminCommandBo bo, String actorId) {
        if (bo == null) {
            throw new ServiceException("人工核对命令不能为空");
        }
        String reason = requireReason(bo.getReason());
        String actor = requireActor(actorId);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("expectedVersion", bo.getExpectedVersion());
        payload.put("reason", reason);
        return commandExecutor.execute(bo.getRequestId(), MANUAL_REVIEW_COMMAND, paymentOrderId, actor, payload, () -> {
            CreditPaymentOrder order = requiredOrder(paymentOrderId);
            if (MANUAL_REVIEW_RESOLVED.equals(order.getManualReviewStatus())) {
                return state(order);
            }
            validateEligible(order, bo.getExpectedVersion());
            LocalDateTime now = LocalDateTime.now();
            int updated = paymentOrderMapper.update(null, Wrappers.<CreditPaymentOrder>lambdaUpdate()
                .set(CreditPaymentOrder::getManualReviewStatus, MANUAL_REVIEW_RESOLVED)
                .set(CreditPaymentOrder::getManualReviewedBy, actor)
                .set(CreditPaymentOrder::getManualReviewedTime, now)
                .set(CreditPaymentOrder::getManualReviewReason, reason)
                .set(CreditPaymentOrder::getUpdateTime, now)
                .set(CreditPaymentOrder::getVersion, order.getVersion() + 1)
                .eq(CreditPaymentOrder::getPaymentOrderId, paymentOrderId)
                .eq(CreditPaymentOrder::getVersion, order.getVersion())
                .eq(CreditPaymentOrder::getPaymentType, "REPAYMENT")
                .eq(CreditPaymentOrder::getStatus, "SUCCESS")
                .eq(CreditPaymentOrder::getFinalFlag, "Y")
                .in(CreditPaymentOrder::getLocalPostingStatus, POSTING_INCOMPLETE)
                .and(wrapper -> wrapper.eq(CreditPaymentOrder::getManualReviewStatus, MANUAL_REVIEW_NONE)
                    .or().isNull(CreditPaymentOrder::getManualReviewStatus)));
            if (updated == 0) {
                CreditPaymentOrder current = requiredOrder(paymentOrderId);
                if (MANUAL_REVIEW_RESOLVED.equals(current.getManualReviewStatus())) {
                    return state(current);
                }
                validateEligible(current, bo.getExpectedVersion());
                throw new ServiceException("支付交易状态已变化，请刷新后重试");
            }
            return state(requiredOrder(paymentOrderId));
        });
    }

    private CreditPaymentOrder requiredOrder(Long paymentOrderId) {
        CreditPaymentOrder order = paymentOrderId == null ? null : paymentOrderMapper.selectById(paymentOrderId);
        if (order == null) {
            throw new ServiceException("支付交易不存在");
        }
        return order;
    }

    private void validateEligible(CreditPaymentOrder order, String expectedVersion) {
        if (!"REPAYMENT".equals(order.getPaymentType())) {
            throw new ServiceException("仅还款支付支持人工核对解除阻塞");
        }
        if (!"SUCCESS".equals(order.getStatus()) || !"Y".equals(order.getFinalFlag())) {
            throw new ServiceException("仅渠道最终成功的还款支付允许人工核对解除阻塞");
        }
        if ("POSTED".equals(order.getLocalPostingStatus())) {
            throw new ServiceException("支付已完成本地入账，不能人工核对解除阻塞");
        }
        if (!POSTING_INCOMPLETE.contains(order.getLocalPostingStatus())) {
            throw new ServiceException("仅本地入账未完成的还款支付允许人工核对解除阻塞");
        }
        if (order.getVersion() == null) {
            throw new ServiceException("支付交易版本缺失，请刷新后重试");
        }
        String currentVersion = String.valueOf(order.getVersion());
        if (expectedVersion == null || !expectedVersion.trim().equals(currentVersion)) {
            throw new ServiceException("支付交易版本已变化，请刷新后重试");
        }
    }

    private Map<String, Object> state(CreditPaymentOrder order) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("paymentOrderId", order.getPaymentOrderId());
        result.put("paymentNo", order.getPaymentNo());
        result.put("action", MANUAL_REVIEW_COMMAND);
        result.put("paymentType", order.getPaymentType());
        result.put("status", order.getStatus());
        result.put("finalFlag", order.getFinalFlag());
        result.put("localPostingStatus", order.getLocalPostingStatus());
        result.put("postingError", order.getPostingError());
        result.put("manualReviewStatus", order.getManualReviewStatus());
        result.put("manualReviewedBy", order.getManualReviewedBy());
        result.put("manualReviewedTime", order.getManualReviewedTime() == null
            ? null : order.getManualReviewedTime().toString());
        result.put("manualReviewReason", order.getManualReviewReason());
        result.put("version", order.getVersion());
        return result;
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ServiceException("人工核对原因不能为空");
        }
        String trimmed = reason.trim();
        if (trimmed.length() > 500) {
            throw new ServiceException("人工核对原因不能超过500字符");
        }
        return PaymentPrivacy.safe(trimmed, 500);
    }

    private static String requireActor(String actorId) {
        if (actorId == null || actorId.isBlank()) {
            throw new ServiceException("人工核对操作人不能为空");
        }
        String actor = actorId.trim();
        if (actor.length() > 64) {
            throw new ServiceException("人工核对操作人标识过长");
        }
        return actor;
    }
}
