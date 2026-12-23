package com.folypay.credit.core.payment;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** 按通用 Cashier 协议实现的真实渠道适配器，供应商、域名和凭证仍须环境确认。 */
@Component
@ConditionalOnProperty(prefix = "credit.payment", name = "provider", havingValue = "cashier")
public class CashierPaymentChannelGateway implements PaymentChannelGateway {

    public static final String PROVIDER = "CASHIER";
    private final CreditPaymentProperties properties;
    private final CashierPaymentClient client;

    public CashierPaymentChannelGateway(CreditPaymentProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.client = new CashierPaymentClient(properties, jsonMapper);
    }

    CashierPaymentChannelGateway(CreditPaymentProperties properties, CashierPaymentClient client) {
        this.properties = properties;
        this.client = client;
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
        requireRoute(request);
        return client.create(request);
    }

    @Override
    public PaymentChannelResponse query(PaymentChannelRequest request) {
        requireRoute(request);
        return client.query(request);
    }

    @Override
    public PaymentChannelResponse instruction(PaymentChannelRequest request) {
        requireRoute(request);
        return client.instruction(request);
    }

    @Override
    public PaymentSettlementResponse settlement(PaymentSettlementRequest request) {
        if (!properties.getCashier().isEnabled()
            || request.getProvider() == null
            || !PROVIDER.equals(request.getProvider().toUpperCase(Locale.ROOT))) {
            throw new ServiceException("Cashier对账路由未启用");
        }
        return client.settlement(request);
    }

    private void requireRoute(PaymentChannelRequest request) {
        if (!properties.getCashier().isEnabled()
            || request.getProvider() == null || !PROVIDER.equals(request.getProvider().toUpperCase(Locale.ROOT))) {
            throw new ServiceException("Cashier支付路由未启用");
        }
    }
}
