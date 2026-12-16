package com.folypay.credit.service.impl;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * 贷后事件批量投递器。同一批次逐项保存回执，部分失败不影响其他事件完成。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreditRiskEventDeliveryService {

    private final ICreditOutboxEventService outboxService;
    private final RiskService riskService;
    private final JsonMapper jsonMapper;

    /** 投递一个有限批次并返回完成数量。 */
    public int compensate(int batchSize) {
        List<CreditOutboxEvent> pending = outboxService.listPendingPostloan(batchSize);
        if (pending.isEmpty()) {
            return 0;
        }
        List<CreditOutboxEvent> deliverable = new ArrayList<>(pending.size());
        List<RemoteRiskEventBo> requests = new ArrayList<>(pending.size());
        for (CreditOutboxEvent event : pending) {
            try {
                if (!EncryptUtils.encryptBySha256(event.getPayloadData()).equals(event.getPayloadHash())) {
                    throw new IllegalStateException("credit贷后事件报文哈希校验失败");
                }
                RemoteRiskEventBo request = jsonMapper.readValue(event.getPayloadData(), RemoteRiskEventBo.class);
                if (!event.getEventId().equals(request.getEventId())) {
                    throw new IllegalStateException("credit贷后事件编号与报文不一致");
                }
                outboxService.markProcessing(event.getOutboxId());
                deliverable.add(event);
                requests.add(request);
            } catch (RuntimeException exception) {
                safeRetry(event.getOutboxId(), exception.getMessage());
            }
        }
        if (requests.isEmpty()) {
            return 0;
        }
        try {
            List<RemoteRiskEventReceipt> receipts = riskService.ingestEventBatch(requests);
            if (receipts == null || receipts.size() != requests.size()) {
                throw new IllegalStateException("risk逐项事件回执数量不一致");
            }
            int completed = 0;
            for (int index = 0; index < requests.size(); index++) {
                RemoteRiskEventReceipt receipt = receipts.get(index);
                Long outboxId = deliverable.get(index).getOutboxId();
                if (receipt == null || !requests.get(index).getEventId().equals(receipt.getEventId())) {
                    safeRetry(outboxId, "risk逐项事件回执缺失或事件编号不匹配");
                    continue;
                }
                try {
                    outboxService.saveEventReceipt(outboxId, receipt);
                    if ("ACCEPTED".equals(receipt.getStatus()) || "DUPLICATE".equals(receipt.getStatus())) {
                        completed++;
                    }
                } catch (RuntimeException exception) {
                    safeRetry(outboxId, exception.getMessage());
                }
            }
            return completed;
        } catch (RuntimeException exception) {
            for (CreditOutboxEvent event : deliverable) {
                safeRetry(event.getOutboxId(), exception.getMessage());
            }
            return 0;
        }
    }

    private void safeRetry(Long outboxId, String error) {
        try {
            outboxService.markRetry(outboxId, error);
        } catch (RuntimeException retryException) {
            log.error("credit贷后事件失败状态保存异常,outboxId={}", outboxId, retryException);
        }
    }
}
