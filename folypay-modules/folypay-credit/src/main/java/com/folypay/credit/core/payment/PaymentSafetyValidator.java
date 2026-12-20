package com.folypay.credit.core.payment;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/**
 * 支付配置成组门禁。异常只包含属性名，不包含地址、凭证、商户或报文内容。
 */
@Component
@RequiredArgsConstructor
public class PaymentSafetyValidator implements InitializingBean {

    private static final Set<String> ALLOWED_CHANNELS = Set.of("SPEI", "OXXO", "CARD", "PAY_PAGE");
    private static final Set<String> ALLOWED_TYPES = Set.of("DOWN_PAYMENT", "DISBURSEMENT", "REPAYMENT");
    private final CreditPaymentProperties properties;
    private final Environment environment;

    @Override
    public void afterPropertiesSet() {
        boolean production = Arrays.stream(environment.getActiveProfiles())
            .anyMatch(profile -> "prod".equalsIgnoreCase(profile) || "production".equalsIgnoreCase(profile));
        String provider = upper(properties.getProvider());
        boolean mockSelected = "MOCK".equals(provider) || "SIM".equals(provider)
            || provider.startsWith("SIM_") || properties.getMock().isEnabled()
            || properties.getChannels().stream().anyMatch(route -> "MOCK".equals(upper(route.getProvider()))
            || "SIM".equals(upper(route.getCode())) || upper(route.getCode()).startsWith("SIM_"));
        if (production && mockSelected) {
            throw new IllegalStateException("Payment configuration rejected: mock or SIM provider is forbidden in production");
        }
        if (mockSelected && (!properties.getMock().isEnabled() || !"MOCK".equals(provider))) {
            throw new IllegalStateException("Payment configuration rejected: simulate mode requires explicit mock.enabled and provider=mock");
        }
        if (!properties.isEnabled() && StringUtils.isBlank(provider)) {
            return;
        }
        if (StringUtils.isBlank(provider)) {
            throw new IllegalStateException("Payment configuration rejected: credit.payment.provider is required");
        }
        if (StringUtils.isBlank(properties.getPayloadKey())) {
            throw new IllegalStateException("Payment configuration rejected: credit.payment.payload-key is required");
        }
        if (properties.getChannels().stream().noneMatch(CreditPaymentProperties.Channel::isEnabled)) {
            throw new IllegalStateException("Payment configuration rejected: at least one enabled payment channel is required");
        }
        for (CreditPaymentProperties.Channel route : properties.getChannels()) {
            if (!route.isEnabled()) {
                continue;
            }
            String code = upper(route.getCode());
            if (!ALLOWED_CHANNELS.contains(code)) {
                throw new IllegalStateException("Payment configuration rejected: unsupported enabled channel " + code);
            }
            if (!"MX".equalsIgnoreCase(route.getCountry())) {
                throw new IllegalStateException("Payment configuration rejected: non-Mexico channel cannot be enabled");
            }
            if (!provider.equals(upper(route.getProvider()))) {
                throw new IllegalStateException("Payment configuration rejected: route provider mismatch for " + code);
            }
            if (StringUtils.isBlank(route.getMerchantId())) {
                throw new IllegalStateException("Payment configuration rejected: route merchant-id is required for " + code);
            }
            if (route.getPaymentTypes() == null || route.getPaymentTypes().isEmpty()
                || route.getPaymentTypes().stream().anyMatch(type -> !ALLOWED_TYPES.contains(upper(type)))) {
                throw new IllegalStateException("Payment configuration rejected: route payment-types invalid for " + code);
            }
        }
        if ("CASHIER".equals(provider)) {
            validateCashier(production);
        } else if (!"MOCK".equals(provider)) {
            throw new IllegalStateException("Payment configuration rejected: no payment adapter for selected provider");
        }
        if (StringUtils.isBlank(properties.getReconcile().getZoneId())) {
            throw new IllegalStateException("Payment configuration rejected: reconciliation timezone is required");
        }
        ZoneCheck.validate(properties.getReconcile().getZoneId());
        if (properties.getReconcile().getAmountTolerance() == null
            || properties.getReconcile().getAmountTolerance().signum() < 0
            || properties.getReconcile().isApproved()
            && StringUtils.isBlank(properties.getReconcile().getApprovalReference())) {
            throw new IllegalStateException("Payment configuration rejected: reconciliation amount-tolerance approval invalid");
        }
    }

    private void validateCashier(boolean production) {
        CreditPaymentProperties.Cashier cashier = properties.getCashier();
        require(cashier.isEnabled(), "credit.payment.cashier.enabled");
        requireText(cashier.getBaseUrl(), "credit.payment.cashier.base-url");
        requireText(cashier.getApiKey(), "credit.payment.cashier.api-key");
        requireText(cashier.getApiSecret(), "credit.payment.cashier.api-secret");
        requireText(cashier.getPlatformCode(), "credit.payment.cashier.platform-code");
        requireText(cashier.getCallbackSecret(), "credit.payment.cashier.callback-secret");
        requireText(cashier.getCallbackUrl(), "credit.payment.cashier.callback-url");
        requireText(cashier.getCreatePath(), "credit.payment.cashier.create-path");
        requireText(cashier.getQueryPath(), "credit.payment.cashier.query-path");
        requireText(cashier.getInstructionPath(), "credit.payment.cashier.instruction-path");
        requireText(cashier.getSettlementPath(), "credit.payment.cashier.settlement-path");
        URI uri;
        try {
            uri = URI.create(cashier.getBaseUrl());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Payment configuration rejected: credit.payment.cashier.base-url invalid");
        }
        if (StringUtils.isBlank(uri.getHost()) || production && !"https".equalsIgnoreCase(uri.getScheme())
            || !production && !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
            throw new IllegalStateException("Payment configuration rejected: credit.payment.cashier.base-url scheme invalid");
        }
        URI callback;
        try {
            callback = URI.create(cashier.getCallbackUrl());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Payment configuration rejected: credit.payment.cashier.callback-url invalid");
        }
        if (StringUtils.isBlank(callback.getHost()) || production && !"https".equalsIgnoreCase(callback.getScheme())) {
            throw new IllegalStateException("Payment configuration rejected: credit.payment.cashier.callback-url scheme invalid");
        }
    }

    private void require(boolean valid, String key) {
        if (!valid) {
            throw new IllegalStateException("Payment configuration rejected: " + key + " is required");
        }
    }

    private void requireText(String value, String key) {
        if (StringUtils.isBlank(value)) {
            throw new IllegalStateException("Payment configuration rejected: " + key + " is required");
        }
    }

    private static String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static final class ZoneCheck {
        static void validate(String zoneId) {
            try {
                java.time.ZoneId.of(zoneId);
            } catch (RuntimeException exception) {
                throw new IllegalStateException("Payment configuration rejected: reconciliation timezone invalid");
            }
        }
    }
}
