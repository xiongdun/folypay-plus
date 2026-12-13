package com.folypay.stream.producer;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * @author xiongdun
 * @since 2026/12/12
 **/
/**
 * KafkaNormalProducer 类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Component
public class KafkaNormalProducer {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    /**
     * send kafka msg
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void sendKafkaMsg() {
        kafkaTemplate.send("test-topic", "hello", "kafkaTest");
    }
}
