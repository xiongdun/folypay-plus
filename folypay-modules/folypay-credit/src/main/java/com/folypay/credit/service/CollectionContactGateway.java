package com.folypay.credit.service;

import java.time.LocalDateTime;

/** 真实催收触达渠道网关契约；未配置真实供应商时不得伪造发送或接通成功。 */
public interface CollectionContactGateway {
    /** 使用稳定请求号发送，结果未知时由 query 按同号恢复。 */
    SendReceipt send(SendCommand command);

    /** 按原请求号查询最终回执，无回执时返回 null。 */
    SendReceipt query(String requestNo);

    /** 发送命令，recipient 仅传给网关，不落明文日志。 */
    record SendCommand(String requestNo, String channel, String recipient, String templateCode,
                       String content, String timezone, LocalDateTime scheduledTime) {
    }

    /** 渠道回执，requestNo 必须与发送请求号一致。 */
    record SendReceipt(String requestNo, String status, String messageId, String code,
                       String message, LocalDateTime receiptTime) {
    }
}
