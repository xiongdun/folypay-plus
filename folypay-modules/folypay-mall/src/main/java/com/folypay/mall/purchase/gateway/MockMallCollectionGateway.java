package com.folypay.mall.purchase.gateway;

import com.folypay.mall.config.properties.MallPurchaseProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 本地 Mock 全款渠道，只有显式开启时存在；不提供真实支付能力。
 */
@Component
@ConditionalOnProperty(prefix = "mall.purchase", name = "mock-online-enabled", havingValue = "true")
public class MockMallCollectionGateway implements MallCollectionGateway {

    public static final String PROVIDER = "MALL_MOCK";
    private final MallPurchaseProperties properties;

    public MockMallCollectionGateway(MallPurchaseProperties properties) {
        this.properties = properties;
    }

    @Override
    public String providerCode() {
        return PROVIDER;
    }

    @Override
    public boolean supports(String channel) {
        return properties.isMockOnlineEnabled() && "CARD".equals(channel);
    }

    @Override
    public Result create(PaymentRequest request) {
        return new Result("WAIT_PAY", null, false, request.amount(), request.currency(), null, null, null);
    }

    @Override
    public Result query(String paymentNo, String businessRequestNo) {
        return new Result("WAIT_PAY", null, false, null, null, null, null, null);
    }

    @Override
    public Result refund(RefundRequest request) {
        return new Result("SUCCESS", "MOCK-REFUND-" + request.refundNo(), true, request.amount(),
            request.currency(), request.amount(), LocalDateTime.now(), null);
    }

    @Override
    public Result queryRefund(String refundNo, String requestNo) {
        return new Result("UNKNOWN", null, false, null, null, null, null, null);
    }
}
