package com.folypay.credit.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.config.properties.CreditCollectionProperties;
import com.folypay.credit.domain.CreditCollectionContactConsent;
import com.folypay.credit.domain.CreditCollectionContactTask;
import com.folypay.credit.domain.bo.CollectionContactConsentBo;
import com.folypay.credit.domain.bo.CollectionContactTaskBo;
import com.folypay.credit.mapper.CreditCollectionContactConsentMapper;
import com.folypay.credit.mapper.CreditCollectionContactTaskMapper;
import com.folypay.credit.service.CollectionContactGateway.SendCommand;
import com.folypay.credit.service.CollectionContactGateway.SendReceipt;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 合规自动触达：校验授权/退订/免打扰、当地时段、时区、节假日和频次上限；
 * 按稳定请求号派发，结果未知不伪造成功，按同号查询真实回执恢复。
 */
@RequiredArgsConstructor
@Service
public class CreditCollectionContactService {

    private static final Set<String> CHANNELS = Set.of("SMS", "WHATSAPP", "CALL", "ROBOT");
    private static final Set<String> CONSENT_STATUSES = Set.of("GRANTED", "REVOKED", "OPT_OUT", "DND");
    private static final Set<String> SUCCESS_STATUSES = Set.of("SUCCESS", "SENT", "DELIVERED", "ANSWERED", "CONNECTED");
    private static final Set<String> FAILED_STATUSES = Set.of("FAILED", "REJECTED", "BOUNCED", "UNDELIVERED");

    private final CreditCollectionContactTaskMapper taskMapper;
    private final CreditCollectionContactConsentMapper consentMapper;
    private final CreditCollectionProperties properties;
    private final JsonMapper jsonMapper;

    @Autowired(required = false)
    private CollectionContactGateway gateway;

    /** 登记授权、退订或免打扰状态；按最新记录生效。 */
    @Transactional(rollbackFor = Exception.class)
    public CreditCollectionContactConsent recordConsent(CollectionContactConsentBo bo) {
        if (bo == null || bo.getCustomerId() == null || StringUtils.isBlank(bo.getChannel())) {
            throw new ServiceException("触达授权缺少客户或渠道");
        }
        String channel = bo.getChannel().trim().toUpperCase(Locale.ROOT);
        if (!CHANNELS.contains(channel)) {
            throw new ServiceException("不支持的触达渠道: " + bo.getChannel());
        }
        String status = StringUtils.blankToDefault(bo.getConsentStatus(), "").trim().toUpperCase(Locale.ROOT);
        if (!CONSENT_STATUSES.contains(status)) {
            throw new ServiceException("授权状态仅支持GRANTED、REVOKED、OPT_OUT或DND");
        }
        String recipient = StringUtils.blankToDefault(bo.getRecipient(), "").trim();
        LocalDateTime now = LocalDateTime.now();
        CreditCollectionContactConsent consent = new CreditCollectionContactConsent();
        consent.setConsentId(IdWorker.getId());
        consent.setCustomerId(bo.getCustomerId());
        consent.setChannel(channel);
        consent.setRecipientHash(recipient.isEmpty() ? "" : EncryptUtils.encryptBySha256(recipient));
        consent.setConsentStatus(status);
        consent.setSource(StringUtils.blankToDefault(bo.getSource(), ""));
        consent.setEffectiveTime(bo.getEffectiveTime() == null ? now : bo.getEffectiveTime());
        consent.setExpireTime(bo.getExpireTime());
        consent.setRemark(StringUtils.blankToDefault(bo.getRemark(), ""));
        consent.setDelFlag("0");
        if (consentMapper.insert(consent) <= 0) {
            throw new ServiceException("触达授权登记失败");
        }
        return consent;
    }

    /** 登记退订/免打扰，后续自动触达直接停止。 */
    public CreditCollectionContactConsent optOut(Long customerId, String channel, String recipient, String source) {
        CollectionContactConsentBo bo = new CollectionContactConsentBo();
        bo.setCustomerId(customerId);
        bo.setChannel(channel);
        bo.setRecipient(recipient);
        bo.setConsentStatus("OPT_OUT");
        bo.setSource(source);
        return recordConsent(bo);
    }

    /** 提交自动触达任务：幂等、授权、频次与允许时段校验后进入调度或停止。 */
    @Transactional(rollbackFor = Exception.class)
    public CreditCollectionContactTask submit(CollectionContactTaskBo bo) {
        if (bo == null || StringUtils.isBlank(bo.getRequestNo())) {
            throw new ServiceException("触达请求编号不能为空");
        }
        String requestNo = bo.getRequestNo().trim();
        CreditCollectionContactTask existing = taskMapper.selectByRequestNo(requestNo);
        if (existing != null) {
            return existing;
        }
        if (bo.getCustomerId() == null || StringUtils.isBlank(bo.getRecipient())) {
            throw new ServiceException("触达任务缺少客户或联系人号码");
        }
        String channel = StringUtils.blankToDefault(bo.getChannel(), "").trim().toUpperCase(Locale.ROOT);
        if (!CHANNELS.contains(channel)) {
            throw new ServiceException("不支持的触达渠道: " + bo.getChannel());
        }
        String timezone = StringUtils.isBlank(bo.getTimezone())
            ? (properties == null ? "America/Mexico_City" : properties.getContactTimezone())
            : bo.getTimezone().trim();
        ZoneId zone;
        try {
            zone = ZoneId.of(timezone);
        } catch (DateTimeException exception) {
            throw new ServiceException("不支持的触达时区: " + timezone);
        }
        String recipient = bo.getRecipient().trim();
        String recipientHash = EncryptUtils.encryptBySha256(recipient);
        LocalDateTime nowLocal = LocalDateTime.now(zone);
        LocalDateTime scheduled = bo.getScheduledTime() == null ? nowLocal : bo.getScheduledTime();
        long id = IdWorker.getId();
        CreditCollectionContactTask task = new CreditCollectionContactTask();
        task.setTaskId(id);
        task.setTaskNo("CT-" + id);
        task.setRequestNo(requestNo);
        task.setCaseId(bo.getCaseId());
        task.setLoanContractId(bo.getLoanContractId());
        task.setCustomerId(bo.getCustomerId());
        task.setChannel(channel);
        task.setRecipientHash(recipientHash);
        task.setRecipientValue(recipient);
        task.setRecipientMasked(mask(recipient));
        task.setTemplateCode(StringUtils.blankToDefault(bo.getTemplateCode(), ""));
        task.setContent(truncate(StringUtils.blankToDefault(bo.getContent(), ""), 500));
        task.setTimezone(timezone);
        task.setScheduledTime(scheduled);
        task.setTaskStatus("PENDING");
        task.setAttemptCount(0);
        task.setExternalRequestNo("");
        task.setExternalMessageId("");
        task.setReceiptStatus("");
        task.setReceiptCode("");
        task.setReceiptMessage("");
        task.setDelayReason("");
        task.setStopReason("");
        task.setRemark("");
        task.setDelFlag("0");
        task.setCreateTime(nowLocal);
        task.setUpdateTime(nowLocal);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("requestNo", requestNo);
        payload.put("channel", channel);
        payload.put("recipientMasked", task.getRecipientMasked());
        payload.put("caseId", bo.getCaseId());
        payload.put("loanContractId", bo.getLoanContractId());
        payload.put("templateCode", task.getTemplateCode());
        payload.put("timezone", timezone);
        payload.put("scheduledTime", scheduled);
        task.setPayloadJson(jsonMapper.writeValueAsString(payload));

        String stopReason = precheck(task, scheduled, nowLocal);
        if (stopReason != null) {
            task.setTaskStatus("STOPPED");
            task.setStopReason(stopReason);
            insert(task);
            return task;
        }
        WindowResult window = nextAllowed(scheduled, zone);
        if (!window.allowed()) {
            task.setScheduledTime(window.adjusted());
            task.setTaskStatus("DELAYED");
            task.setDelayReason(window.reason());
            insert(task);
            return task;
        }
        task.setTaskStatus(scheduled.isAfter(nowLocal) ? "SCHEDULED" : "PENDING");
        insert(task);
        return task;
    }

    /** 派发到期任务；结果未知保持UNKNOWN且不重复发送，等待同请求号查询恢复。 */
    @Transactional(rollbackFor = Exception.class)
    public List<CreditCollectionContactTask> dispatchDue(LocalDateTime now, int batchSize) {
        LocalDateTime dispatchTime = now == null ? LocalDateTime.now() : now;
        List<CreditCollectionContactTask> due = taskMapper.selectDue(dispatchTime,
            Math.max(1, Math.min(batchSize, 500)));
        if (due == null || due.isEmpty()) {
            return List.of();
        }
        List<CreditCollectionContactTask> processed = new ArrayList<>();
        for (CreditCollectionContactTask task : due) {
            processed.add(dispatchTask(task, dispatchTime));
        }
        return processed;
    }

    /** 派发单条任务，按原请求号执行并只接受同号真实回执。 */
    @Transactional(rollbackFor = Exception.class)
    public CreditCollectionContactTask dispatchTask(Long taskId, LocalDateTime now) {
        CreditCollectionContactTask task = taskId == null ? null : taskMapper.selectById(taskId);
        if (task == null) {
            throw new ServiceException("触达任务不存在: " + taskId);
        }
        return dispatchTask(task, now == null ? LocalDateTime.now() : now);
    }

    private CreditCollectionContactTask dispatchTask(CreditCollectionContactTask task, LocalDateTime now) {
        if (Set.of("SENT", "FAILED", "STOPPED", "CANCELED", "UNKNOWN").contains(task.getTaskStatus())) {
            return task;
        }
        if (task.getScheduledTime() != null && task.getScheduledTime().isAfter(now)) {
            return task;
        }
        String stopReason = precheck(task, task.getScheduledTime() == null ? now : task.getScheduledTime(), now);
        if (stopReason != null) {
            task.setTaskStatus("STOPPED");
            task.setStopReason(stopReason);
            taskMapper.updateById(task);
            return task;
        }
        task.setTaskStatus("SENDING");
        task.setAttemptCount((task.getAttemptCount() == null ? 0 : task.getAttemptCount()) + 1);
        task.setLastAttemptTime(now);
        task.setExternalRequestNo(task.getRequestNo());
        taskMapper.updateById(task);
        if (gateway == null) {
            return markUnknown(task, "CHANNEL_GATEWAY_NOT_CONFIGURED", null);
        }
        try {
            SendReceipt receipt = gateway.send(new SendCommand(task.getRequestNo(), task.getChannel(),
                task.getRecipientValue(), task.getTemplateCode(), task.getContent(), task.getTimezone(),
                task.getScheduledTime()));
            return applyReceipt(task, receipt, now);
        } catch (RuntimeException exception) {
            try {
                SendReceipt receipt = gateway.query(task.getRequestNo());
                if (receipt != null) {
                    return applyReceipt(task, receipt, now);
                }
            } catch (RuntimeException ignored) {
                // 查询失败也保持结果未知，不伪造成功
            }
            return markUnknown(task, "SEND_RESULT_UNKNOWN", null);
        }
    }

    /** 恢复结果未知任务：按原请求号查询，不重复发送。 */
    @Transactional(rollbackFor = Exception.class)
    public List<CreditCollectionContactTask> recoverUnknown(int batchSize) {
        List<CreditCollectionContactTask> unknown = taskMapper.selectUnknown(Math.max(1, Math.min(batchSize, 500)));
        if (unknown == null || unknown.isEmpty()) {
            return List.of();
        }
        if (gateway == null) {
            return unknown;
        }
        LocalDateTime now = LocalDateTime.now();
        List<CreditCollectionContactTask> processed = new ArrayList<>();
        for (CreditCollectionContactTask task : unknown) {
            try {
                SendReceipt receipt = gateway.query(task.getRequestNo());
                if (receipt != null) {
                    processed.add(applyReceipt(task, receipt, now));
                } else {
                    processed.add(task);
                }
            } catch (RuntimeException exception) {
                processed.add(task);
            }
        }
        return processed;
    }

    /** 查询指定请求的触达任务。 */
    public CreditCollectionContactTask queryByRequestNo(String requestNo) {
        return StringUtils.isBlank(requestNo) ? null : taskMapper.selectByRequestNo(requestNo.trim());
    }

    private String precheck(CreditCollectionContactTask task, LocalDateTime scheduled, LocalDateTime now) {
        CreditCollectionContactConsent consent = consentMapper.selectLatest(task.getCustomerId(),
            task.getChannel(), task.getRecipientHash());
        if (consent == null) {
            return "NO_CONSENT";
        }
        if (!"GRANTED".equals(consent.getConsentStatus())) {
            return "CONSENT_" + consent.getConsentStatus();
        }
        if (consent.getExpireTime() != null && consent.getExpireTime().isBefore(scheduled)) {
            return "CONSENT_EXPIRED";
        }
        int maxAttempts = properties == null ? 3 : properties.getMaxContactAttemptsPerPeriod();
        int periodDays = properties == null ? 7 : properties.getContactPeriodDays();
        LocalDateTime since = (scheduled == null ? now : scheduled).minusDays(Math.max(1, periodDays));
        long attempts = taskMapper.countAttemptsSince(task.getCustomerId(), task.getRecipientHash(), since);
        if (attempts >= maxAttempts) {
            return "FREQUENCY_LIMIT";
        }
        return null;
    }

    private CreditCollectionContactTask applyReceipt(CreditCollectionContactTask task, SendReceipt receipt,
                                                     LocalDateTime now) {
        if (receipt == null) {
            return markUnknown(task, "NO_RECEIPT", null);
        }
        if (StringUtils.isBlank(receipt.requestNo()) || !task.getRequestNo().equals(receipt.requestNo())) {
            task.setReceiptStatus("UNKNOWN");
            task.setReceiptMessage("回执请求号与发送请求号不一致");
            return markUnknown(task, "RECEIPT_REQUEST_MISMATCH", null);
        }
        String status = StringUtils.blankToDefault(receipt.status(), "UNKNOWN").trim().toUpperCase(Locale.ROOT);
        task.setExternalMessageId(StringUtils.blankToDefault(receipt.messageId(), ""));
        task.setReceiptStatus(status);
        task.setReceiptCode(StringUtils.blankToDefault(receipt.code(), ""));
        task.setReceiptMessage(truncate(StringUtils.blankToDefault(receipt.message(), ""), 500));
        task.setReceiptTime(receipt.receiptTime() == null ? now : receipt.receiptTime());
        if (SUCCESS_STATUSES.contains(status)) {
            task.setTaskStatus("SENT");
            task.setStopReason("");
        } else if (FAILED_STATUSES.contains(status)) {
            task.setTaskStatus("FAILED");
            task.setStopReason("CHANNEL_FAILED");
        } else {
            task.setTaskStatus("UNKNOWN");
            if (StringUtils.isBlank(task.getStopReason())) {
                task.setStopReason("RESULT_UNKNOWN");
            }
        }
        taskMapper.updateById(task);
        return task;
    }

    private CreditCollectionContactTask markUnknown(CreditCollectionContactTask task, String reason,
                                                    SendReceipt receipt) {
        task.setTaskStatus("UNKNOWN");
        task.setReceiptStatus(receipt == null ? "UNKNOWN" : StringUtils.blankToDefault(receipt.status(), "UNKNOWN"));
        task.setStopReason(reason);
        if (StringUtils.isBlank(task.getReceiptMessage())) {
            task.setReceiptMessage(reason);
        }
        taskMapper.updateById(task);
        return task;
    }

    private void insert(CreditCollectionContactTask task) {
        if (taskMapper.insert(task) <= 0) {
            throw new ServiceException("触达任务保存失败");
        }
    }

    private WindowResult nextAllowed(LocalDateTime candidate, ZoneId zone) {
        int start = properties == null ? 8 : properties.getContactWindowStart();
        int end = properties == null ? 20 : properties.getContactWindowEnd();
        Set<String> holidays = properties == null || properties.getContactHolidays() == null
            ? Set.of() : Set.copyOf(properties.getContactHolidays());
        LocalDateTime local = candidate.withNano(0);
        boolean holiday = holidays.contains(local.toLocalDate().toString());
        int hour = local.getHour();
        boolean allowed = !holiday && hour >= start && hour < end;
        if (allowed) {
            return new WindowResult(true, local, "");
        }
        String reason = holiday ? "HOLIDAY" : "OUTSIDE_CONTACT_WINDOW";
        LocalDate date;
        if (holiday || hour >= end) {
            date = local.toLocalDate().plusDays(1);
        } else {
            date = local.toLocalDate();
        }
        LocalDateTime adjusted = date.atTime(start, 0);
        while (holidays.contains(adjusted.toLocalDate().toString())) {
            adjusted = adjusted.plusDays(1).toLocalDate().atTime(start, 0);
        }
        return new WindowResult(false, adjusted, reason);
    }

    private String mask(String recipient) {
        if (recipient == null || recipient.isEmpty()) {
            return "";
        }
        if (recipient.length() <= 4) {
            return "****";
        }
        return "***" + recipient.substring(recipient.length() - 4);
    }

    private String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    private record WindowResult(boolean allowed, LocalDateTime adjusted, String reason) {
    }
}
