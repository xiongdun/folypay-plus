package com.folypay.risk.core.outbox;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskOutboxEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * HTTP 回调通道的 Outbox 投递实现；未配置外部地址时显式失败以进入重试/死信，不伪造成功。
 */
@Component
@ConditionalOnProperty(prefix = "risk.outbox", name = "channel", havingValue = "http")
public class HttpRiskOutboxPublisher implements RiskOutboxPublisher {

    private final RestClient restClient;
    private final String publishUrl;

    public HttpRiskOutboxPublisher(@Value("${risk.outbox.publish-url:}") String publishUrl) {
        this.restClient = RestClient.builder().build();
        this.publishUrl = publishUrl;
    }

    @Override
    public void publish(RiskOutboxEvent event) {
        if (StringUtils.isBlank(publishUrl)) {
            throw new ServiceException("风险Outbox投递地址未配置(risk.outbox.publish-url)，禁止标记发布成功");
        }
        try {
            restClient.post()
                .uri(publishUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Risk-Event-Id", event.getEventId())
                .header("X-Risk-Payload-Hash", event.getPayloadHash())
                .body(event.getPayloadData())
                .retrieve()
                .toBodilessEntity();
        } catch (RuntimeException exception) {
            throw new ServiceException("风险Outbox投递失败: eventId=" + event.getEventId(), exception);
        }
    }
}
