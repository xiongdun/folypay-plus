package com.folypay.mall.store.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.store.domain.StoreOperationAudit;
import com.folypay.mall.store.mapper.StoreOperationAuditMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 持久化门店操作审计，调用方只传脱敏摘要。 */
@Service
@RequiredArgsConstructor
public class StoreAuditService {
    private final StoreOperationAuditMapper auditMapper;

    @Transactional(rollbackFor = Exception.class)
    public void record(StoreSession session, Long orderId, String requestId, String action,
                       Integer evidenceVersion, String beforeStatus, String afterStatus,
                       String recoveryReason, String sanitizedDetail) {
        insert(session, orderId, requestId, action, evidenceVersion, beforeStatus, afterStatus,
            recoveryReason, sanitizedDetail);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void recordIndependent(StoreSession session, Long orderId, String requestId, String action,
                                  Integer evidenceVersion, String beforeStatus, String afterStatus,
                                  String recoveryReason, String sanitizedDetail) {
        insert(session, orderId, requestId, action, evidenceVersion, beforeStatus, afterStatus,
            recoveryReason, sanitizedDetail);
    }

    private void insert(StoreSession session, Long orderId, String requestId, String action,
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
            "(?i)(password|token|authorization|vin|phone)\\s*[:=]\\s*(?:Bearer\\s+)?[^,;，\\s]+", "$1=***");
        audit.setDetail(detail.length() > 500 ? detail.substring(0, 500) : detail);
        audit.setCreateTime(MallTime.now());
        auditMapper.insert(audit);
    }

    public List<StoreWorkbenchModels.AuditEntry> history(Long orderId, Long storeId) {
        return auditMapper.selectList(com.folypay.common.mybatis.core.query.QueryBuilder
            .lambda(StoreOperationAudit.class)
            .eq(true, StoreOperationAudit::getOrderId, orderId)
            .eq(true, StoreOperationAudit::getStoreId, storeId)
            .orderByDesc(StoreOperationAudit::getAuditId).build()).stream().map(audit -> {
                StoreWorkbenchModels.AuditEntry entry = new StoreWorkbenchModels.AuditEntry();
                entry.setAuditId(audit.getAuditId());
                entry.setEmployeeId(audit.getEmployeeId());
                entry.setStoreId(audit.getStoreId());
                entry.setRequestId(audit.getRequestId());
                entry.setAction(audit.getAction());
                entry.setEvidenceVersion(audit.getEvidenceVersion());
                entry.setBeforeStatus(audit.getBeforeStatus());
                entry.setAfterStatus(audit.getAfterStatus());
                entry.setRecoveryReason(audit.getRecoveryReason());
                entry.setDetail(audit.getDetail());
                entry.setCreateTime(audit.getCreateTime());
                return entry;
            }).toList();
    }
}
