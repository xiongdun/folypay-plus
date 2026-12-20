package com.folypay.mall.store.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.store.domain.StoreOperationAudit;
import com.folypay.mall.store.mapper.StoreOperationAuditMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 持久化门店操作审计，调用方只传脱敏摘要。 */
@Service
@RequiredArgsConstructor
public class StoreAuditService {
    private final StoreOperationAuditMapper auditMapper;

    public void record(StoreSession session, Long orderId, String requestId, String action,
                       Integer evidenceVersion, String beforeStatus, String afterStatus,
                       String recoveryReason, String sanitizedDetail) {
        StoreOperationAudit audit = new StoreOperationAudit();
        audit.setAuditId(IdWorker.getId());
        audit.setEmployeeId(session == null ? null : session.employeeId());
        audit.setStoreId(session == null ? null : session.storeId());
        audit.setOrderId(orderId);
        audit.setRequestId(requestId);
        audit.setAction(action);
        audit.setEvidenceVersion(evidenceVersion);
        audit.setBeforeStatus(beforeStatus);
        audit.setAfterStatus(afterStatus);
        audit.setRecoveryReason(recoveryReason);
        String detail = sanitizedDetail == null ? "" : sanitizedDetail.replaceAll(
            "(?i)(password|token|authorization|vin|phone)\\s*[:=]\\s*[^,;\\s]+", "$1=***");
        audit.setDetail(detail.length() > 500 ? detail.substring(0, 500) : detail);
        audit.setCreateTime(MallTime.now());
        auditMapper.insert(audit);
    }
}
