package com.folypay.stream.producer;

import lombok.extern.slf4j.Slf4j;
import com.folypay.stream.config.RabbitConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Component
public class NormalRabbitProducer {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    /**
     * send
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void send(String message) {
        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE_NAME, RabbitConfig.ROUTING_KEY, message);
        log.info("【生产者】Message send: " + message);
    }
}
