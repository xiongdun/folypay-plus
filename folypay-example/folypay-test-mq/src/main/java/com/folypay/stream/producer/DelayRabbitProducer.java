package com.folypay.stream.producer;

import lombok.extern.slf4j.Slf4j;
import com.folypay.stream.config.RabbitTtlQueueConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * @author xiongdun
 * @since 2026/12/12
 **/
/**
 * DelayRabbitProducer 类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Component
public class DelayRabbitProducer {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    /**
     * send delay message
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void sendDelayMessage(String message, long delay) {
        rabbitTemplate.convertAndSend(
            RabbitTtlQueueConfig.DELAY_EXCHANGE_NAME,
            RabbitTtlQueueConfig.DELAY_ROUTING_KEY, message, message1 -> {
                message1.getMessageProperties().setDelayLong(delay);
                return message1;
            });
        log.info("【生产者】Delayed message send: " + message);
    }

}
