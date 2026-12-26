package com.folypay.risk.event;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.mapper.RiskBehaviorViewMapper;
import com.folypay.risk.mapper.RiskEventMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 基于唯一风险事件重建借据行为时点视图。 */
@Service
@RequiredArgsConstructor
public class RiskBehaviorViewService {

    private final RiskEventMapper eventMapper;
    private final RiskBehaviorViewMapper behaviorMapper;
    private final JsonMapper jsonMapper;

    /** 重建本次事件时点；晚到时按事件时间重算所有受影响时点并返回最新视图。 */
    public RiskBehaviorView recalculate(RiskEvent event) {
        String reason = "Y".equals(event.getLateFlag())
            ? "晚到事件按发生时间重算:" + event.getEventId() + ",接收时间:" + event.getReceivedTime()
            : "事件接收:" + event.getEventId();
        RiskBehaviorView eventView = rebuild(event.getLoanContractId(), event.getOccurredTime(), reason);
        if (!"Y".equals(event.getLateFlag())) {
            return eventView;
        }
        List<RiskBehaviorView> affected = behaviorMapper.selectList(Wrappers.<RiskBehaviorView>lambdaQuery()
            .eq(RiskBehaviorView::getLoanContractId, event.getLoanContractId())
            .ge(RiskBehaviorView::getAsOfTime, event.getOccurredTime())
            .orderByAsc(RiskBehaviorView::getAsOfTime));
        RiskBehaviorView latestView = null;
        if (affected != null) {
            for (RiskBehaviorView affectedView : affected) {
                RiskBehaviorView rebuilt = rebuild(event.getLoanContractId(), affectedView.getAsOfTime(),
                    "晚到事件触发受影响时点重算:" + event.getEventId() + ",接收时间:" + event.getReceivedTime());
                if (latestView == null || !rebuilt.getAsOfTime().isBefore(latestView.getAsOfTime())) {
                    latestView = rebuilt;
                }
            }
        }
        RiskEvent latest = latest(event.getLoanContractId());
        if (latestView == null && latest != null && latest.getOccurredTime().isAfter(event.getOccurredTime())) {
            latestView = rebuild(event.getLoanContractId(), latest.getOccurredTime(),
                "晚到事件触发当前视图重算:" + event.getEventId() + ",接收时间:" + event.getReceivedTime());
        }
        return latestView == null ? eventView : latestView;
    }

    /** 查询不晚于指定时点的最近行为视图。 */
    public RiskBehaviorView queryAt(Long loanContractId, LocalDateTime asOfTime) {
        return behaviorMapper.selectOne(Wrappers.<RiskBehaviorView>lambdaQuery()
            .eq(RiskBehaviorView::getLoanContractId, loanContractId)
            .le(RiskBehaviorView::getAsOfTime, asOfTime)
            .orderByDesc(RiskBehaviorView::getAsOfTime)
            .last("limit 1"));
    }

    /** 使用已去重且按发生时间排序的事件确定性重建。 */
    public RiskBehaviorView rebuild(Long loanContractId, LocalDateTime asOfTime, String reason) {
        List<RiskEvent> events = eventMapper.selectList(Wrappers.<RiskEvent>lambdaQuery()
            .eq(RiskEvent::getLoanContractId, loanContractId)
            .le(RiskEvent::getOccurredTime, asOfTime)
            .orderByAsc(RiskEvent::getOccurredTime)
            .orderByAsc(RiskEvent::getEventRecordId));
        RiskBehaviorView view = behaviorMapper.selectOne(Wrappers.<RiskBehaviorView>lambdaQuery()
            .eq(RiskBehaviorView::getLoanContractId, loanContractId)
            .eq(RiskBehaviorView::getAsOfTime, asOfTime));
        boolean existing = view != null;
        if (!existing) {
            view = new RiskBehaviorView();
            view.setBehaviorId(IdWorker.getId());
            view.setLoanContractId(loanContractId);
            view.setAsOfTime(asOfTime);
            view.setVersion(0);
        }
        int overdue = 0;
        int repayment = 0;
        int collection = 0;
        int lostContact = 0;
        int promiseKept = 0;
        int promiseBroken = 0;
        int partialRepayment = 0;
        int extension = 0;
        int complaint = 0;
        int contactChange = 0;
        BigDecimal repaid = BigDecimal.ZERO;
        BigDecimal remaining = null;
        boolean currentOverdue = false;
        Long customerId = null;
        for (RiskEvent event : events) {
            customerId = event.getCustomerId();
            RemoteRiskEventBo payload = jsonMapper.readValue(event.getPayloadData(), RemoteRiskEventBo.class);
            Map<String, Object> snapshot = payload.getContextSnapshot() == null ? Map.of() : payload.getContextSnapshot();
            switch (event.getEventType()) {
                case "LOAN_DISBURSED" -> {
                    Object principal = snapshot.get("principal");
                    if (principal != null) {
                        remaining = decimal(principal);
                    }
                }
                case "OVERDUE" -> {
                    overdue++;
                    currentOverdue = true;
                }
                case "REPAY_VERIFIED" -> {
                    repayment++;
                    BigDecimal amount = decimal(snapshot.get("verifiedAmount"));
                    repaid = repaid.add(amount);
                    remaining = remainingAfter(snapshot, remaining, amount);
                    currentOverdue = Boolean.TRUE.equals(snapshot.get("overdue"));
                }
                case "EARLY_REPAY", "EARLY_REPAYMENT" -> {
                    repayment++;
                    BigDecimal amount = repayAmount(snapshot);
                    repaid = repaid.add(amount);
                    remaining = remainingAfter(snapshot, remaining, amount);
                    currentOverdue = Boolean.TRUE.equals(snapshot.get("overdue"));
                }
                case "PARTIAL_REPAY", "PARTIAL_REPAYMENT" -> {
                    partialRepayment++;
                    repayment++;
                    BigDecimal amount = repayAmount(snapshot);
                    repaid = repaid.add(amount);
                    remaining = remainingAfter(snapshot, remaining, amount);
                    Object overdueFlag = snapshot.get("overdue");
                    if (overdueFlag != null) {
                        currentOverdue = Boolean.TRUE.equals(overdueFlag);
                    }
                }
                case "SETTLED" -> {
                    currentOverdue = false;
                    remaining = BigDecimal.ZERO;
                }
                case "LOAN_EXTENSION", "EXTENSION" -> {
                    extension++;
                    Object overdueFlag = snapshot.get("overdue");
                    if (overdueFlag != null) {
                        currentOverdue = Boolean.TRUE.equals(overdueFlag);
                    }
                }
                case "COLLECTION_RESULT" -> {
                    collection++;
                    if (lostContact(snapshot)) {
                        lostContact++;
                    }
                    if (complaint(snapshot)) {
                        complaint++;
                    }
                }
                case "LOST_CONTACT" -> {
                    collection++;
                    lostContact++;
                }
                case "COMPLAINT" -> {
                    collection++;
                    complaint++;
                }
                case "CONTACT_CHANGED", "CONTACT_CHANGE" -> contactChange++;
                case "PROMISE_KEPT" -> promiseKept++;
                case "PROMISE_BROKEN" -> promiseBroken++;
                default -> {
                    // 放款等事件保留在来源依据中，不重复折算还款或逾期次数
                }
            }
        }
        int risk = Math.min(1000, overdue * 100 + lostContact * 200 + promiseBroken * 80
            + complaint * 30 + (currentOverdue ? 100 : 0));
        BigDecimal behaviorScore = BigDecimal.valueOf(1000L - risk)
            .add(BigDecimal.valueOf(Math.min(100, repayment * 20L + promiseKept * 15L)))
            .min(BigDecimal.valueOf(1000)).setScale(2, RoundingMode.HALF_UP);
        view.setCustomerId(customerId);
        view.setCalculatedTime(LocalDateTime.now());
        view.setEventCount(events.size());
        view.setOverdueCount(overdue);
        view.setRepaymentCount(repayment);
        view.setCollectionCount(collection);
        view.setLostContactCount(lostContact);
        view.setCurrentOverdueFlag(currentOverdue ? "Y" : "N");
        view.setRepaidAmount(repaid);
        view.setRemainingAmount(remaining);
        view.setPartialRepaymentCount(partialRepayment);
        view.setExtensionCount(extension);
        view.setComplaintCount(complaint);
        view.setContactChangeCount(contactChange);
        view.setBehaviorScore(behaviorScore);
        view.setSourceEventIds(events.stream().map(RiskEvent::getEventId).collect(Collectors.joining(",")));
        view.setRecalcReason(reason);
        if (existing) {
            behaviorMapper.updateById(view);
        } else {
            behaviorMapper.insert(view);
        }
        return view;
    }

    private RiskEvent latest(Long loanContractId) {
        return eventMapper.selectOne(Wrappers.<RiskEvent>lambdaQuery()
            .eq(RiskEvent::getLoanContractId, loanContractId)
            .orderByDesc(RiskEvent::getOccurredTime)
            .orderByDesc(RiskEvent::getEventRecordId)
            .last("limit 1"));
    }

    private boolean lostContact(Map<String, Object> snapshot) {
        if (snapshot == null) {
            return false;
        }
        if ("LOST_CONTACT".equals(snapshot.get("collectionResult"))
            || "LOST_CONTACT".equals(snapshot.get("structuredResult"))
            || "Y".equals(snapshot.get("lostContactFlag"))) {
            return true;
        }
        Object structuredPayload = snapshot.get("structuredPayload");
        return structuredPayload != null && structuredPayload.toString().contains("\"lostContactFlag\":\"Y\"");
    }

    private boolean complaint(Map<String, Object> snapshot) {
        if ("COMPLAINT".equals(snapshot.get("collectionResult"))
            || "COMPLAINT".equals(snapshot.get("structuredResult"))
            || "Y".equals(snapshot.get("complaintFlag"))) {
            return true;
        }
        Object structuredPayload = snapshot.get("structuredPayload");
        return structuredPayload != null && structuredPayload.toString().contains("\"complaintFlag\":\"Y\"");
    }

    private BigDecimal repayAmount(Map<String, Object> snapshot) {
        for (String key : List.of("verifiedAmount", "repaidAmount", "amount", "eventAmount")) {
            Object value = snapshot.get(key);
            if (value != null && !value.toString().isBlank()) {
                return decimal(value);
            }
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal remainingAfter(Map<String, Object> snapshot, BigDecimal current, BigDecimal amount) {
        Object explicit = snapshot.get("remainingAmount");
        if (explicit != null && !explicit.toString().isBlank()) {
            return decimal(explicit);
        }
        if (current == null) {
            return null;
        }
        return current.subtract(amount).max(BigDecimal.ZERO);
    }

    private BigDecimal decimal(Object value) {
        return value == null || value.toString().isBlank() ? BigDecimal.ZERO : new BigDecimal(value.toString());
    }
}
