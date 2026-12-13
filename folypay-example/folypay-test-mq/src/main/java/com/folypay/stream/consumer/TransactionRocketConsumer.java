package com.folypay.stream.consumer;

import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * @author xiongdun
 * @since 2026/12/12
 **/
/**
 * TransactionRocketConsumer 类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Component
@RocketMQMessageListener(topic = "transaction-topic", consumerGroup = "transaction-group")
public class TransactionRocketConsumer implements RocketMQListener<String> {

    /**
     * on message
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void onMessage(String message) {
        log.info("【消费者】===>接收事务消息：{}", message);
    }

}
