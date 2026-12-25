package com.folypay.credit.core.payment;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 非生产模拟渠道；仅由系统参数开关选择，生产Profile永不加载。
 */
@Component
@Profile("!prod & !production")
public class MockPaymentChannelGateway implements PaymentChannelGateway {

    public static final String PROVIDER = "MOCK";
    private final CreditPaymentProperties properties;
    private final PaymentMockSwitch paymentMockSwitch;

    public MockPaymentChannelGateway(CreditPaymentProperties properties, PaymentMockSwitch paymentMockSwitch) {
        this.properties = properties;
        this.paymentMockSwitch = paymentMockSwitch;
    }

    @Override
    public String providerCode() {
        return PROVIDER;
    }

    @Override
    public boolean supports(String channel) {
        return "SPEI".equals(channel) || "OXXO".equals(channel)
            || "CARD".equals(channel) || "PAY_PAGE".equals(channel);
    }

    @Override
    public PaymentChannelResponse create(PaymentChannelRequest request) {
        return response(request, false);
    }

    @Override
    public PaymentChannelResponse query(PaymentChannelRequest request) {
        return response(request, true);
    }

    private PaymentChannelResponse response(PaymentChannelRequest request, boolean query) {
        if (request.getProvider() == null || !PROVIDER.equalsIgnoreCase(request.getProvider())) {
            throw new ServiceException("模拟渠道只能由显式MOCK路由调用");
        }
        String mode = paymentMockSwitch.enabled() ? "SUCCESS_SYNC"
            : properties.getMock().getResult() == null ? "WAIT_PAY"
            : properties.getMock().getResult().trim().toUpperCase(Locale.ROOT);
        String status = switch (mode) {
            case "SUCCESS", "FAILED", "EXPIRED", "PROCESSING", "UNKNOWN" -> mode;
            case "SUCCESS_SYNC" -> "SUCCESS";
            default -> "WAIT_PAY";
        };
        PaymentChannelResponse response = new PaymentChannelResponse();
        response.setStatus(status);
        response.setChannelStatus("SIM-" + properties.getMock().getChannelStatus());
        response.setChannelTradeNo("SIM-MOCK-" + request.getPaymentNo());
        response.setReferenceNo(properties.getMock().getReferenceNo() == null
            ? "SIMREF" + request.getPaymentNo() : properties.getMock().getReferenceNo());
        response.setPayUrl(properties.getMock().getPayUrl());
        response.setPaymentInstruction("SIMULATED payment instruction; not real funds");
        response.setAmount(request.getAmount());
        response.setValidUntil(LocalDateTime.now().plusHours(24));
        if ("SUCCESS".equals(status)) {
            response.setReceivedAmount(request.getAmount());
            response.setCurrency(request.getCurrency());
            response.setFinalTime(LocalDateTime.now());
        } else if ("FAILED".equals(status)) {
            response.setFailureCode(properties.getMock().getFailureCode());
            response.setFailureMessage("explicit non-production simulated failure");
            response.setFinalTime(LocalDateTime.now());
        } else if ("EXPIRED".equals(status)) {
            response.setFailureCode("SIMULATED_EXPIRED");
            response.setFailureMessage("explicit non-production simulated expiry");
            response.setFinalTime(LocalDateTime.now());
        }
        return response;
    }
}
