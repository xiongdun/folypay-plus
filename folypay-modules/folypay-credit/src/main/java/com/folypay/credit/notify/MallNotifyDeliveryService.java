package com.folypay.credit.notify;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
import com.folypay.mall.api.RemoteMallService;
import com.folypay.mall.api.domain.RemoteInstallmentCreditResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentDownPaymentResultBo;
import com.folypay.mall.api.domain.RemoteInstallmentLoanResultBo;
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
            try {
                if (!EncryptUtils.encryptBySha256(event.getPayloadData()).equals(event.getPayloadHash())) {
                    throw new IllegalStateException("商城回写事件报文哈希校验失败");
                }
                outboxService.markProcessing(event.getOutboxId());
                dispatch(event);
                outboxService.markCompleted(event.getOutboxId());
                completed++;
            } catch (RuntimeException exception) {
                safeRetry(event.getOutboxId(), exception.getMessage());
            }
        }
        return completed;
    }

    private void dispatch(CreditOutboxEvent event) {
        if (CreditOutboxEventServiceImpl.MALL_CREDIT_RESULT.equals(event.getEventType())) {
            RemoteInstallmentCreditResultBo bo = jsonMapper.readValue(event.getPayloadData(), RemoteInstallmentCreditResultBo.class);
            remoteMallService.notifyCreditResult(bo);
        } else if (CreditOutboxEventServiceImpl.MALL_LOAN_RESULT.equals(event.getEventType())) {
            RemoteInstallmentLoanResultBo bo = jsonMapper.readValue(event.getPayloadData(), RemoteInstallmentLoanResultBo.class);
            remoteMallService.notifyLoanResult(bo);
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
