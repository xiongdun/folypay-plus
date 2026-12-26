package com.folypay.risk.event;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import com.folypay.risk.domain.bo.RiskEventBo;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import com.folypay.risk.service.IRiskEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 风险事件批量接收应用服务，仅负责校验、去重与接收持久化。
 */
@Service
@RequiredArgsConstructor
public class RiskEventApplicationService {

    private static final Set<String> SUPPORTED_TYPES = Set.of("LOAN_DISBURSED", "REPAY_VERIFIED", "OVERDUE",
        "OVERDUE_CORRECTED", "SETTLED", "WRITTEN_OFF", "COLLECTION_RESULT", "LINE_CHANGED",
        "EARLY_REPAY", "PARTIAL_REPAY", "LOAN_EXTENSION", "PROMISE_CREATED", "PROMISE_KEPT", "PROMISE_BROKEN",
        "LOST_CONTACT", "COMPLAINT", "CONTACT_CHANGED");

    private final IRiskEventService eventService;
    private final JsonMapper jsonMapper;
    private final RiskEventInboundService inboundService;

    @Autowired(required = false)
    private RiskOperationalMetrics operationalMetrics;

    /**
     * 逐项接收事件，单项参数错误不影响同批其他事件。
     *
     * @param events 风险事件集合
     * @return 与输入顺序一致的接收回执，空输入返回空列表
     */
    public List<RemoteRiskEventReceipt> ingestBatch(List<RemoteRiskEventBo> events) {
        if (events == null || events.isEmpty()) {
            return List.of();
        }
        List<RemoteRiskEventReceipt> receipts = new ArrayList<>(events.size());
        for (RemoteRiskEventBo event : events) {
            RemoteRiskEventReceipt receipt = ingestOne(event);
            receipts.add(receipt);
            if (operationalMetrics != null) {
                operationalMetrics.recordEventReceipt(receipt.getStatus());
            }
        }
        return receipts;
    }

    private RemoteRiskEventReceipt ingestOne(RemoteRiskEventBo event) {
        String validationError = validate(event);
        if (validationError != null) {
            return receipt(event == null ? null : event.getEventId(), "REJECTED", false, validationError);
        }
        if (eventService.queryByEventId(event.getEventId()) != null) {
            return receipt(event.getEventId(), "DUPLICATE", true, "事件已接收");
        }
        String payload = jsonMapper.writeValueAsString(event);
        LocalDateTime now = LocalDateTime.now();
        RiskEventBo bo = new RiskEventBo();
        bo.setEventId(event.getEventId());
        bo.setEventType(event.getEventType());
        bo.setSchemaVersion(event.getSchemaVersion());
        bo.setTraceId(event.getTraceId());
        bo.setBizType(event.getBizType());
        bo.setBizId(event.getBizId());
        bo.setBizNo(event.getBizNo());
        bo.setCustomerId(event.getCustomerId());
        bo.setProductId(event.getProductId());
        bo.setCreditContractId(event.getCreditContractId());
        bo.setLoanContractId(event.getLoanContractId());
        // 与目标表 datetime(3) 精度对齐，确保当前事件参与同事务的行为时点重建。
        bo.setOccurredTime(event.getOccurredAt().truncatedTo(ChronoUnit.MILLIS));
        bo.setReceivedTime(now);
        bo.setAvailableTime(now);
        bo.setPayloadData(payload);
        bo.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        bo.setProcessStatus("RECEIVED");
        bo.setLateFlag("N");
        bo.setRecalcFlag("N");
        fillTypedSnapshot(bo, event);
        try {
            inboundService.accept(bo);
            return receipt(event.getEventId(), "ACCEPTED", false, "接收成功");
        } catch (DuplicateKeyException exception) {
            if (eventService.queryByEventId(event.getEventId()) != null) {
                return receipt(event.getEventId(), "DUPLICATE", true, "事件已接收");
            }
            return receipt(event.getEventId(), "REJECTED", false, "事件关联数据唯一性冲突");
        } catch (RuntimeException exception) {
            String message = exception.getMessage() == null ? "事件处理失败" : exception.getMessage();
            return receipt(event.getEventId(), "REJECTED", false,
                message.substring(0, Math.min(message.length(), 500)));
        }
    }

    private void fillTypedSnapshot(RiskEventBo bo, RemoteRiskEventBo event) {
        Map<String, Object> snapshot = event.getContextSnapshot() == null ? Map.of() : event.getContextSnapshot();
        bo.setScheduleId(longValue(snapshot.get("scheduleId")));
        bo.setRepayApplyId("REPAY".equals(event.getBizType()) ? event.getBizId() : null);
        bo.setCollectionRecordId(longValue(snapshot.get("collectionRecordId")));
        Object amount = firstPresent(snapshot, "verifiedAmount", "repaidAmount", "remainingAmount", "principal", "amount");
        bo.setEventAmount(amount == null ? null : new BigDecimal(amount.toString()));
        bo.setCurrency(text(snapshot.get("currency")));
        Object days = snapshot.get("overdueDays");
        bo.setOverdueDays(days == null ? null : Integer.valueOf(days.toString()));
        bo.setDueTime(dateTime(snapshot.get("dueDate")));
        bo.setPromiseTime(dateTime(snapshot.get("promiseDate")));
        bo.setCollectionType(text(snapshot.get("collectionType")));
        bo.setCollectionResult(text(snapshot.get("collectionResult")));
        bo.setCalculationVersion(text(snapshot.get("calculationVersion")));
    }

    private Object firstPresent(Map<String, Object> snapshot, String... keys) {
        for (String key : keys) {
            Object value = snapshot.get(key);
            if (value != null && !value.toString().isBlank()) {
                return value;
            }
        }
        return null;
    }

    private Long longValue(Object value) {
        return value == null || value.toString().isBlank() ? null : Long.valueOf(value.toString());
    }

    private LocalDateTime dateTime(Object value) {
        return value == null || value.toString().isBlank() ? null : LocalDateTime.parse(value.toString());
    }

    private String text(Object value) {
        return value == null ? "" : value.toString();
    }

    private String validate(RemoteRiskEventBo event) {
        if (event == null) {
            return "事件不能为空";
        }
        if (StringUtils.isBlank(event.getEventId())) {
            return "全局事件编号不能为空";
        }
        if (StringUtils.isBlank(event.getEventType())) {
            return "事件类型不能为空";
        }
        if (!SUPPORTED_TYPES.contains(event.getEventType())) {
            return "不支持的事件类型:" + event.getEventType();
        }
        if (StringUtils.isBlank(event.getBizType())) {
            return "业务类型不能为空";
        }
        if (event.getBizId() == null) {
            return "业务标识不能为空";
        }
        if (event.getCustomerId() == null) {
            return "客户ID不能为空";
        }
        if (event.getLoanContractId() == null) {
            return "借据关联不能为空";
        }
        if (event.getOccurredAt() == null) {
            return "事件发生时间不能为空";
        }
        if (StringUtils.isBlank(event.getSchemaVersion())) {
            return "事件模式版本不能为空";
        }
        return null;
    }

    private RemoteRiskEventReceipt receipt(String eventId, String status, boolean duplicated, String message) {
        RemoteRiskEventReceipt receipt = new RemoteRiskEventReceipt();
        receipt.setEventId(eventId);
        receipt.setStatus(status);
        receipt.setDuplicated(duplicated);
        receipt.setMessage(message);
        return receipt;
    }
}
