package com.folypay.credit.service.impl;

import cn.hutool.crypto.digest.HMac;
import cn.hutool.crypto.digest.HmacAlgorithm;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditBehaviorEvent;
import com.folypay.credit.domain.bo.CreditBehaviorEventBatchBo;
import com.folypay.credit.domain.bo.CreditBehaviorEventItemBo;
import com.folypay.credit.domain.vo.CreditBehaviorEventReceiptVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditBehaviorEventMapper;
import com.folypay.credit.service.ICreditBehaviorEventService;
import com.folypay.credit.service.ICreditConsentService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 结构化申请行为事件服务实现：服务端时间、授权与采集开关校验、批次/事件幂等去重、
 * 属性脱敏与保留期清理。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@RequiredArgsConstructor
@Service
public class CreditBehaviorEventServiceImpl implements ICreditBehaviorEventService {

    private static final String EVENT_CONSENT_KEY = "BEHAVIOR_EVENT";

    private static final String MASK = "******";

    private static final Pattern SENSITIVE_KEY = Pattern.compile(
        "(?i)^(.*(phone|mobile|document|curp|rfc|idcard|identity|bank|account|card|password|token|secret"
            + "|address|email|contact|name).*|.*(value|inputvalue|text|content|plain|raw).*)$");

    private final CreditApplyMapper applyMapper;
    private final CreditBehaviorEventMapper eventMapper;
    private final ICreditConsentService consentService;
    private final CreditBehaviorProperties behaviorProperties;
    private final JsonMapper jsonMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditBehaviorEventReceiptVo ingest(String applyNo, CreditBehaviorEventBatchBo batch) {
        if (StringUtils.isBlank(applyNo)) {
            throw new ServiceException("授信申请编号不能为空");
        }
        if (batch == null || batch.getEvents() == null || batch.getEvents().isEmpty()) {
            throw new ServiceException("行为事件批次不能为空");
        }
        if (!behaviorProperties.isEventEnabled()) {
            throw new ServiceException("行为事件采集未开启");
        }
        if (behaviorProperties.getEventBatchSize() > 0
            && batch.getEvents().size() > behaviorProperties.getEventBatchSize()) {
            throw new ServiceException("行为事件批次超过单批上限");
        }
        CreditApply apply = applyMapper.selectByApplyNo(applyNo);
        if (apply == null) {
            throw new ServiceException("授信申请不存在:" + applyNo);
        }
        String batchNo = batch.getBatchNo().trim();
        for (CreditBehaviorEventItemBo item : batch.getEvents()) {
            validateItem(item);
        }
        String consentType = StringUtils.blankToDefault(behaviorProperties.consentTypeFor(EVENT_CONSENT_KEY),
            EVENT_CONSENT_KEY);
        consentService.requireValidConsent(batch.getConsentId(), apply.getApplyId(), consentType);
        String hashKey = behaviorProperties.getHashKey();
        if (StringUtils.isBlank(hashKey)) {
            throw new ServiceException("未配置行为数据哈希密钥");
        }

        LocalDateTime receivedTime = LocalDateTime.now();
        Set<String> seenEventNos = new HashSet<>();
        List<String> batchEventNos = eventMapper.selectEventNosByApplyAndBatch(apply.getApplyId(), batchNo);
        if (batchEventNos != null) {
            seenEventNos.addAll(batchEventNos);
        }
        int inserted = 0;
        int duplicate = 0;
        for (CreditBehaviorEventItemBo item : batch.getEvents()) {
            String eventNo = item.getEventNo().trim();
            if (!seenEventNos.add(eventNo)) {
                duplicate++;
                continue;
            }
            if (eventMapper.selectByEventNo(eventNo) != null) {
                duplicate++;
                continue;
            }
            CreditBehaviorEvent entity = buildEvent(apply, batch, item, hashKey, receivedTime, batchNo, eventNo);
            try {
                if (eventMapper.insert(entity) <= 0) {
                    throw new ServiceException("行为事件保存失败");
                }
                inserted++;
            } catch (DuplicateKeyException exception) {
                duplicate++;
            }
        }
        CreditBehaviorEventReceiptVo receipt = new CreditBehaviorEventReceiptVo();
        receipt.setBatchNo(batchNo);
        receipt.setAccepted(true);
        receipt.setReceivedCount(batch.getEvents().size());
        receipt.setInsertedCount(inserted);
        receipt.setDuplicateCount(duplicate);
        receipt.setReceivedTime(receivedTime);
        return receipt;
    }

    @Override
    public int cleanupExpired(LocalDateTime now) {
        if (behaviorProperties.getEventRetentionDays() <= 0) {
            return 0;
        }
        LocalDateTime reference = now == null ? LocalDateTime.now() : now;
        LocalDateTime cutoff = reference.minusDays(behaviorProperties.getEventRetentionDays());
        return eventMapper.deleteBefore(cutoff);
    }

    private void validateItem(CreditBehaviorEventItemBo item) {
        if (item == null || StringUtils.isBlank(item.getEventNo())) {
            throw new ServiceException("事件编号不能为空");
        }
        if (StringUtils.isBlank(item.getEventType())) {
            throw new ServiceException("事件类型不能为空");
        }
        if (item.getEventTime() == null) {
            throw new ServiceException("事件发生时间不能为空");
        }
        if (!behaviorProperties.isEventAllowed(item.getEventType())) {
            throw new ServiceException("行为事件类型未开放采集:" + item.getEventType());
        }
    }

    private CreditBehaviorEvent buildEvent(CreditApply apply, CreditBehaviorEventBatchBo batch,
                                          CreditBehaviorEventItemBo item, String hashKey,
                                          LocalDateTime receivedTime, String batchNo, String eventNo) {
        CreditBehaviorEvent entity = new CreditBehaviorEvent();
        entity.setEventId(IdWorker.getId());
        entity.setEventNo(eventNo);
        entity.setBatchNo(batchNo);
        entity.setApplyId(apply.getApplyId());
        entity.setCustomerId(apply.getCustomerId());
        entity.setSessionId(StringUtils.blankToDefault(batch.getSessionId(), ""));
        entity.setEventType(item.getEventType().trim());
        entity.setPageCode(StringUtils.blankToDefault(item.getPageCode(), ""));
        entity.setFieldCode(StringUtils.blankToDefault(item.getFieldCode(), ""));
        entity.setEventTime(item.getEventTime());
        entity.setReceivedTime(receivedTime);
        entity.setClientTime(item.getClientTime());
        entity.setDeviceIdHash(hash(batch.getDeviceId(), hashKey));
        entity.setIpHash(hash(batch.getIp(), hashKey));
        entity.setAttributesJson(jsonMapper.writeValueAsString(sanitizeAttributes(item.getAttributes())));
        entity.setConsentId(batch.getConsentId());
        entity.setSourcePlatform(StringUtils.blankToDefault(batch.getSourcePlatform(), "").toUpperCase(Locale.ROOT));
        entity.setSdkVersion(StringUtils.blankToDefault(batch.getSdkVersion(), ""));
        entity.setCreateTime(receivedTime);
        entity.setUpdateTime(receivedTime);
        entity.setDelFlag("0");
        return entity;
    }

    private String hash(String raw, String hashKey) {
        if (StringUtils.isBlank(raw)) {
            return "";
        }
        HMac mac = new HMac(HmacAlgorithm.HmacSHA256, hashKey.getBytes(StandardCharsets.UTF_8));
        return mac.digestHex(raw.trim());
    }

    private Map<String, Object> sanitizeAttributes(Map<String, Object> attributes) {
        Map<String, Object> sanitized = new LinkedHashMap<>();
        if (attributes == null) {
            return sanitized;
        }
        for (Map.Entry<String, Object> entry : attributes.entrySet()) {
            String key = StringUtils.blankToDefault(entry.getKey(), "");
            if (SENSITIVE_KEY.matcher(key).matches()) {
                sanitized.put(key, MASK);
            } else {
                sanitized.put(key, sanitizeValue(entry.getValue()));
            }
        }
        return sanitized;
    }

    private Object sanitizeValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> nested = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = StringUtils.blankToDefault(String.valueOf(entry.getKey()), "");
                if (SENSITIVE_KEY.matcher(key).matches()) {
                    nested.put(key, MASK);
                } else {
                    nested.put(key, sanitizeValue(entry.getValue()));
                }
            }
            return nested;
        }
        if (value instanceof List<?> list) {
            List<Object> nested = new ArrayList<>(list.size());
            for (Object item : list) {
                nested.add(sanitizeValue(item));
            }
            return nested;
        }
        if (value instanceof String text && text.length() > 500) {
            return text.substring(0, 500);
        }
        return value;
    }
}
