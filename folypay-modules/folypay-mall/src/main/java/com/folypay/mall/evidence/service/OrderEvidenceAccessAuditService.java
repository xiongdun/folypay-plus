package com.folypay.mall.evidence.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.evidence.domain.OrderEvidenceAccessAudit;
import com.folypay.mall.evidence.mapper.OrderEvidenceAccessAuditMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 订单影像访问审计独立落库，不记录影像内容、证件号或对象存储地址。 */
@Service
@RequiredArgsConstructor
public class OrderEvidenceAccessAuditService {

    private final OrderEvidenceAccessAuditMapper auditMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void record(String actorType, Long actorId, Long storeId, String orderNo, String category,
                       String evidenceCode, String action, boolean allowed, String reason) {
        OrderEvidenceAccessAudit audit = new OrderEvidenceAccessAudit();
        audit.setAuditId(IdWorker.getId());
        audit.setActorType(truncate(defaultText(actorType, "UNKNOWN"), 16));
        audit.setActorId(actorId == null ? 0L : actorId);
        audit.setStoreId(storeId);
        audit.setOrderNo(truncate(defaultText(orderNo, "-"), 40));
        audit.setCategory(truncate(category, 32));
        audit.setEvidenceCode(truncate(evidenceCode, 32));
        audit.setAction(truncate(defaultText(action, "LIST"), 16));
        audit.setAllowed(allowed ? "Y" : "N");
        audit.setReason(truncate(reason, 500));
        audit.setRequestId(IdUtil.fastSimpleUUID());
        audit.setCreateTime(MallTime.now());
        auditMapper.insert(audit);
    }

    private static String defaultText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
