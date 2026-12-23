package com.folypay.credit.admin.service;

import com.folypay.credit.admin.domain.CreditAdminAccessLog;
import com.folypay.credit.admin.mapper.CreditAdminAccessLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 敏感资源访问审计。即使上层业务事务回滚，允许或拒绝的访问尝试也独立保留。
 */
@Service
@RequiredArgsConstructor
public class CreditAdminAccessLogService {

    private final CreditAdminAccessLogMapper accessLogMapper;

    /**
     * 记录一次敏感资源访问尝试。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String actorId, String actionType, String resourceType, String resourceId,
                       boolean allowed, String reason, String requestId) {
        CreditAdminAccessLog log = new CreditAdminAccessLog();
        log.setActorId(truncate(defaultText(actorId, "anonymous"), 128));
        log.setActionType(truncate(defaultText(actionType, "ACCESS"), 64));
        log.setResourceType(truncate(defaultText(resourceType, "UNKNOWN"), 64));
        log.setResourceId(truncate(defaultText(resourceId, "-"), 128));
        log.setAllowedFlag(allowed ? "Y" : "N");
        log.setReason(truncate(reason, 500));
        log.setRequestId(truncate(requestId, 128));
        log.setCreateTime(LocalDateTime.now());
        accessLogMapper.insert(log);
    }

    private static String defaultText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}
