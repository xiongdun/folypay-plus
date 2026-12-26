package com.folypay.risk.core.outbox;

import com.folypay.risk.domain.RiskOutboxEvent;

/**
 * 风险 Outbox 事件投递端口，由真实消息通道或回调通道实现。
 */
@FunctionalInterface
public interface RiskOutboxPublisher {

    /**
     * 投递一条事件；投递异常必须抛出，不得返回伪成功。
     *
     * @param event 待投递 Outbox 事件，事件编号在重试中保持不变
     */
    void publish(RiskOutboxEvent event);
}
