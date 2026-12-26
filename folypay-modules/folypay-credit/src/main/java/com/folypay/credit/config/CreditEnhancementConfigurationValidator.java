package com.folypay.credit.config;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.config.properties.CreditBehaviorProperties;
import com.folypay.credit.config.properties.CreditCollectionProperties;
import com.folypay.credit.config.properties.CreditDeviceProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;

/**
 * 进件新增采集与催收分案配置门禁：默认关闭、启用时必填项缺失拒绝、生产环境禁止 Mock。
 * 异常信息只包含属性名，不包含地址、标识或凭证。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Component
@RequiredArgsConstructor
public class CreditEnhancementConfigurationValidator implements InitializingBean {

    private final CreditBehaviorProperties behavior;
    private final CreditDeviceProperties device;
    private final CreditCollectionProperties collection;
    private final Environment environment;

    @Override
    public void afterPropertiesSet() {
        boolean production = isProduction();
        validateBehaviorEvents();
        validateDevice(production);
        validateCollection(production);
    }

    private void validateBehaviorEvents() {
        if (!behavior.isEventEnabled()) {
            if (!behavior.getEventAllowedTypes().isEmpty()) {
                throw rejected("credit.behavior.event-enabled is required before configuring event-allowed-types");
            }
            return;
        }
        if (StringUtils.isBlank(behavior.getHashKey())) {
            throw rejected("credit.behavior.hash-key is required when events are enabled");
        }
        if (behavior.getEventAllowedTypes().isEmpty()) {
            throw rejected("credit.behavior.event-allowed-types requires at least one event type");
        }
        if (behavior.getEventBatchSize() <= 0) {
            throw rejected("credit.behavior.event-batch-size must be positive");
        }
        if (behavior.getEventRetentionDays() <= 0) {
            throw rejected("credit.behavior.event-retention-days must be positive");
        }
    }

    private void validateDevice(boolean production) {
        if (device.isMockEnabled() && production) {
            throw rejected("credit.device.mock-enabled is forbidden in production");
        }
        if (!device.isEnabled()) {
            if (StringUtils.isNotBlank(device.getProvider()) || StringUtils.isNotBlank(device.getBaseUrl())
                || StringUtils.isNotBlank(device.getApiKey()) || StringUtils.isNotBlank(device.getApiSecret())
                || device.isMockEnabled()) {
                throw rejected("credit.device.enabled is required before configuring device access");
            }
            return;
        }
        requireText(device.getProvider(), "credit.device.provider");
        requireText(device.getHashKey(), "credit.device.hash-key");
        requireText(device.getHashKeyVersion(), "credit.device.hash-key-version");
        if (device.getRetentionDays() <= 0) {
            throw rejected("credit.device.retention-days must be positive");
        }
        if (!"SDK".equalsIgnoreCase(device.getProvider())) {
            validateHttpUrl(device.getBaseUrl(), "credit.device.base-url", production);
            requireText(device.getApiKey(), "credit.device.api-key");
            requireText(device.getApiSecret(), "credit.device.api-secret");
        }
    }

    private void validateCollection(boolean production) {
        if (collection.isMockEnabled() && production) {
            throw rejected("credit.collection.mock-enabled is forbidden in production");
        }
        if (!collection.isEnabled() && (collection.isAssignmentEnabled() || collection.isConfigurableStrategyEnabled()
            || collection.isOutsourcingEnabled() || collection.isMockEnabled())) {
            throw rejected("credit.collection.enabled is required before enabling a collection capability");
        }
        if (collection.isAssignmentEnabled() && !collection.isConfigurableStrategyEnabled()) {
            throw rejected("credit.collection.configurable-strategy-enabled is required before assignment");
        }
        if (collection.isOutsourcingEnabled()
            && (!collection.isOutsourcingApproved() || StringUtils.isBlank(collection.getApprovalReference()))) {
            throw rejected("credit.collection.outsourcing approval is required before outsourcing");
        }
        if (collection.getMaxCasesPerCollector() <= 0) {
            throw rejected("credit.collection.max-cases-per-collector must be positive");
        }
        if (collection.getContactWindowStart() < 0 || collection.getContactWindowEnd() > 24
            || collection.getContactWindowStart() >= collection.getContactWindowEnd()) {
            throw rejected("credit.collection contact window invalid");
        }
        if (collection.getMaxContactAttemptsPerPeriod() <= 0 || collection.getContactPeriodDays() <= 0) {
            throw rejected("credit.collection contact limits must be positive");
        }
    }

    private boolean isProduction() {
        for (String profile : environment.getActiveProfiles()) {
            if ("prod".equalsIgnoreCase(profile) || "production".equalsIgnoreCase(profile)) {
                return true;
            }
        }
        return false;
    }

    private static void validateHttpUrl(String value, String key, boolean production) {
        requireText(value, key);
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException exception) {
            throw rejected(key + " invalid");
        }
        if (StringUtils.isBlank(uri.getHost())) {
            throw rejected(key + " invalid");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (production && !"https".equals(scheme) || !production && !"http".equals(scheme) && !"https".equals(scheme)) {
            throw rejected(key + " scheme invalid");
        }
    }

    private static void requireText(String value, String key) {
        if (StringUtils.isBlank(value)) {
            throw rejected(key + " is required");
        }
    }

    private static IllegalStateException rejected(String message) {
        return new IllegalStateException("Credit configuration rejected: " + message);
    }
}
