package com.folypay.credit.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.RemoteIdentityVerificationVo;
import com.folypay.credit.domain.CreditIdentityCallbackEvent;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.folypay.credit.mapper.CreditIdentityCallbackEventMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** 身份回跳先持久化再核验供应商结果；无效归属和重放不得推进验证或KYC。 */
@Service
@RequiredArgsConstructor
public class IdentityCallbackService {

    private static final String PROVIDER = "KYNECT";
    private static final String EVENT_KIND = "REDIRECT_CODE";
    private final CreditIdentityCallbackEventMapper eventMapper;
    private final CreditIdentityVerificationMapper verificationMapper;
    private final IIdentityVerificationService verificationService;

    /** 返回已持久化事件摘要；bizNum必须对应当前有效的KYNECT活体验证。 */
    public CreditIdentityCallbackEvent acceptKynectReturn(String bizNum, String requestId) {
        if (StringUtils.isBlank(bizNum) || StringUtils.isBlank(requestId)
            || bizNum.length() > 128 || requestId.length() > 128
            || !bizNum.matches("[A-Za-z0-9_\\-]+") || !requestId.matches("[A-Za-z0-9_\\-.]+")) {
            throw new ServiceException("身份验证回跳参数不合法");
        }
        String eventHash = eventHash(requestId);
        CreditIdentityCallbackEvent existing = eventMapper.lambda()
            .eq(CreditIdentityCallbackEvent::getProvider, PROVIDER)
            .eq(CreditIdentityCallbackEvent::getEventKeyHash, eventHash).one();
        if (existing != null) {
            return existing;
        }
        CreditIdentityVerification verification = verificationMapper.lambda()
            .eq(CreditIdentityVerification::getVerificationRequestId, bizNum).one();
        boolean owned = ownsKynectLiveness(verification);
        String raw = "biz_num=" + bizNum + "&request_id=" + requestId;
        CreditIdentityCallbackEvent event = new CreditIdentityCallbackEvent();
        event.setEventPk(IdWorker.getId());
        event.setProvider(PROVIDER);
        event.setEventKind(EVENT_KIND);
        event.setEventKeyHash(eventHash);
        event.setEventType("H5_LITE_RETURN");
        if (owned) {
            event.setVerificationRequestId(verification.getVerificationRequestId());
            event.setApplyId(verification.getApplyId());
            event.setMallOrderNo(verification.getMallOrderNo());
            event.setCustomerId(verification.getCustomerId());
        }
        event.setProviderRequestId(requestId);
        event.setStatus(owned ? "RECEIVED" : "EXCEPTION");
        event.setErrorCode(owned ? null : "OWNERSHIP_UNKNOWN");
        event.setPayloadData(raw);
        event.setPayloadHash(DigestUtil.sha256Hex(raw));
        event.setReceivedTime(LocalDateTime.now());
        event.setVersion(0);
        try {
            eventMapper.insert(event);
        } catch (DuplicateKeyException exception) {
            existing = eventMapper.lambda().eq(CreditIdentityCallbackEvent::getProvider, PROVIDER)
                .eq(CreditIdentityCallbackEvent::getEventKeyHash, eventHash).one();
            if (existing == null) {
                throw new ServiceException("身份回跳事件并发持久化，请按原请求号重试");
            }
            return existing;
        }
        if (!owned) {
            return event;
        }
        return process(event, verification);
    }

    private CreditIdentityCallbackEvent process(CreditIdentityCallbackEvent event,
                                                CreditIdentityVerification verification) {
        event.setStatus("PROCESSING");
        event.setErrorCode(null);
        event.setProcessedTime(null);
        if (eventMapper.updateById(event) != 1) {
            event.setStatus("EXCEPTION");
            event.setErrorCode("EVENT_CONCURRENT_UPDATE");
            eventMapper.updateById(event);
            return event;
        }
        if (StringUtils.isNotBlank(verification.getProviderRequestId())
            && !Objects.equals(verification.getProviderRequestId(), event.getProviderRequestId())) {
            event.setStatus("EXCEPTION");
            event.setErrorCode("PROVIDER_REQUEST_CONFLICT");
            event.setProcessedTime(LocalDateTime.now());
            eventMapper.updateById(event);
            return event;
        }
        verification.setProviderRequestId(event.getProviderRequestId());
        if (verificationMapper.updateById(verification) != 1) {
            event.setStatus("EXCEPTION");
            event.setErrorCode("VERIFICATION_CONCURRENT_UPDATE");
            event.setProcessedTime(LocalDateTime.now());
            eventMapper.updateById(event);
            return event;
        }
        RemoteIdentityVerificationVo result;
        try {
            result = verificationService.recover(verification.getMallOrderNo(), verification.getCreditApplyNo(),
                verification.getCustomerId(), verification.getVerificationRequestId());
        } catch (RuntimeException exception) {
            event.setStatus("RECEIVED");
            event.setErrorCode("PROVIDER_RECOVERY_RETRYABLE");
            eventMapper.updateById(event);
            return event;
        }
        if (result == null) {
            event.setStatus("EXCEPTION");
            event.setErrorCode("VERIFICATION_NOT_FOUND");
        } else if ("PASS".equals(result.getStatus()) || "REJECT".equals(result.getStatus())
            || "EXPIRED".equals(result.getStatus())) {
            event.setStatus("PROCESSED");
            event.setErrorCode(null);
            event.setProcessedTime(LocalDateTime.now());
        } else if ("PROCESSING".equals(result.getStatus())) {
            event.setStatus("RECEIVED");
            event.setErrorCode(null);
            eventMapper.updateById(event);
            return event;
        } else {
            event.setStatus("EXCEPTION");
            event.setErrorCode(result.getFailureCode() == null ? "PROVIDER_RESULT_NOT_FINAL"
                : result.getFailureCode());
        }
        eventMapper.updateById(event);
        return event;
    }

    /** SnailJob按有限批次恢复已持久化但未得到最终结果的回跳，不创建新供应商会话。 */
    public int recoverPending(int limit) {
        int batch = Math.max(1, Math.min(limit, 500));
        List<CreditIdentityCallbackEvent> pending = eventMapper.lambda()
            .eq(CreditIdentityCallbackEvent::getProvider, PROVIDER)
            .eq(CreditIdentityCallbackEvent::getEventKind, EVENT_KIND)
            .eq(CreditIdentityCallbackEvent::getStatus, "RECEIVED")
            .orderByAsc(CreditIdentityCallbackEvent::getReceivedTime)
            .last("LIMIT " + batch).list();
        int processed = 0;
        for (CreditIdentityCallbackEvent event : pending) {
            CreditIdentityVerification verification = verificationMapper.lambda()
                .eq(CreditIdentityVerification::getVerificationRequestId, event.getVerificationRequestId()).one();
            if (!ownsKynectLiveness(verification)) {
                event.setStatus("EXCEPTION");
                event.setErrorCode("OWNERSHIP_UNKNOWN");
                event.setProcessedTime(LocalDateTime.now());
                eventMapper.updateById(event);
                continue;
            }
            if (StringUtils.isBlank(verification.getProviderRequestId())) {
                verification.setProviderRequestId(event.getProviderRequestId());
                if (verificationMapper.updateById(verification) != 1) {
                    event.setStatus("EXCEPTION");
                    event.setErrorCode("VERIFICATION_CONCURRENT_UPDATE");
                    event.setProcessedTime(LocalDateTime.now());
                    eventMapper.updateById(event);
                    continue;
                }
            } else if (!Objects.equals(verification.getProviderRequestId(), event.getProviderRequestId())) {
                event.setStatus("EXCEPTION");
                event.setErrorCode("PROVIDER_REQUEST_CONFLICT");
                event.setProcessedTime(LocalDateTime.now());
                eventMapper.updateById(event);
                continue;
            }
            CreditIdentityCallbackEvent result = process(event, verification);
            if ("PROCESSED".equals(result.getStatus())) {
                processed++;
            }
        }
        return processed;
    }

    private boolean ownsKynectLiveness(CreditIdentityVerification verification) {
        return verification != null && PROVIDER.equalsIgnoreCase(verification.getProvider())
            && "LIVENESS".equals(verification.getVerificationType())
            && "Y".equals(verification.getValidFlag()) && "PROCESSING".equals(verification.getStatus());
    }

    private String eventHash(String requestId) {
        return DigestUtil.sha256Hex(PROVIDER + "|" + EVENT_KIND + "|" + requestId);
    }
}
