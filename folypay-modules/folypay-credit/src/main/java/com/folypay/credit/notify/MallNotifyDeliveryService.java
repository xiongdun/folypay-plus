package com.folypay.credit.notify;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
import com.folypay.mall.api.RemoteMallService;
import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanSettledBo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * 商城回写事件投递器。逐条校验哈希、投递至 mall, 失败重试不阻断其他事件。
 *
 * @author xiongdun
 * @since 2026/12/18
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MallNotifyDeliveryService {

    private final ICreditOutboxEventService outboxService;
    private final JsonMapper jsonMapper;

    @DubboReference(check = false, timeout = 3000, retries = 0)
    private RemoteMallService remoteMallService;

    /**
     * 投递一个有限批次并返回成功数量。
     */
    public int compensate(int batchSize) {
        List<CreditOutboxEvent> pending = outboxService.listPendingMall(batchSize);
        int completed = 0;
        for (CreditOutboxEvent event : pending) {
            if (deliver(event)) {
                completed++;
            }
        }
        return completed;
    }

    /** 提交后立即投递单个待发事件，失败仍保留 Outbox 由补偿作业重试。 */
    public boolean dispatchById(Long outboxId) {
        CreditOutboxEvent event = outboxId == null ? null : outboxService.queryById(outboxId);
        if (event == null || !List.of("PENDING", "RETRY").contains(event.getPublishStatus())) {
            return false;
        }
        return deliver(event);
    }

    private boolean deliver(CreditOutboxEvent event) {
        try {
            if (!EncryptUtils.encryptBySha256(event.getPayloadData()).equals(event.getPayloadHash())) {
                throw new IllegalStateException("商城回写事件报文哈希校验失败");
            }
            outboxService.markProcessing(event.getOutboxId());
            dispatch(event);
            outboxService.markCompleted(event.getOutboxId());
            return true;
        } catch (RuntimeException exception) {
            safeRetry(event.getOutboxId(), exception.getMessage());
            return false;
        }
    }

    private void dispatch(CreditOutboxEvent event) {
        if (CreditOutboxEventServiceImpl.MALL_CREDIT_RESULT.equals(event.getEventType())) {
            RemoteInstallmentCreditResultBo bo = jsonMapper.readValue(event.getPayloadData(), RemoteInstallmentCreditResultBo.class);
            remoteMallService.notifyCreditResult(bo);
        } else if (CreditOutboxEventServiceImpl.MALL_LOAN_RESULT.equals(event.getEventType())) {
            RemoteInstallmentLoanResultBo bo = jsonMapper.readValue(event.getPayloadData(), RemoteInstallmentLoanResultBo.class);
            remoteMallService.notifyLoanResult(bo);
        } else if (CreditOutboxEventServiceImpl.MALL_LOAN_SETTLED.equals(event.getEventType())) {
            RemoteInstallmentLoanSettledBo bo = jsonMapper.readValue(event.getPayloadData(),
                RemoteInstallmentLoanSettledBo.class);
            remoteMallService.notifyLoanSettled(bo);
        } else if (CreditOutboxEventServiceImpl.MALL_DOWN_PAYMENT_RESULT.equals(event.getEventType())) {
            RemoteInstallmentDownPaymentResultBo bo = jsonMapper.readValue(event.getPayloadData(),
                RemoteInstallmentDownPaymentResultBo.class);
            remoteMallService.notifyDownPaymentResult(bo);
        } else {
            throw new IllegalStateException("未知商城回写事件类型:" + event.getEventType());
        }
    }

    private void safeRetry(Long outboxId, String error) {
        try {
            outboxService.markRetry(outboxId, error);
        } catch (RuntimeException retryException) {
            log.error("商城回写失败状态保存异常,outboxId={}", outboxId, retryException);
        }
    }

}
