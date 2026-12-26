package com.folypay.risk.config;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.config.properties.RiskBlacklistProperties;
import com.folypay.risk.config.properties.RiskExternalDataProperties;
import com.folypay.risk.config.properties.RiskFraudProperties;
import com.folypay.risk.config.properties.RiskModelServiceProperties;
import com.folypay.risk.config.properties.RiskPostloanProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 风控新增能力配置门禁：默认关闭、启用时必填项缺失拒绝、生产环境禁止 Mock。
 * 异常信息只包含属性名，不包含地址或凭证。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Component
@RequiredArgsConstructor
public class RiskEnhancementConfigurationValidator implements InitializingBean {

    private static final Set<String> DEGRADE_PATHS = Set.of("FAIL", "MANUAL", "WAITING_DATA");

    private final RiskExternalDataProperties externalData;
    private final RiskModelServiceProperties modelService;
    private final RiskFraudProperties fraud;
    private final RiskBlacklistProperties blacklist;
    private final RiskPostloanProperties postloan;
    private final Environment environment;

    @Override
    public void afterPropertiesSet() {
        boolean production = isProduction();
        validateExternalData(production);
        validateModelService(production);
        validateFraud(production);
        validateBlacklist(production);
        validatePostloan(production);
    }

    private void validateExternalData(boolean production) {
        requireDegradePath(externalData.getDegradePath(), "risk.external-data.degrade-path");
        if (externalData.getMaxCallsPerDecision() <= 0) {
            throw rejected("risk.external-data.max-calls-per-decision must be positive");
        }
        if (!externalData.isEnabled()) {
            if (externalData.getProviders().values().stream().anyMatch(RiskExternalDataProperties.Provider::isEnabled)
                || externalData.getProviders().values().stream().anyMatch(RiskExternalDataProperties.Provider::isMockEnabled)) {
                throw rejected("risk.external-data.enabled is required before enabling a provider");
            }
            return;
        }
        long enabledCount = externalData.getProviders().values().stream()
            .filter(RiskExternalDataProperties.Provider::isEnabled).count();
        if (enabledCount == 0) {
            throw rejected("risk.external-data.providers requires at least one enabled provider");
        }
        for (Map.Entry<String, RiskExternalDataProperties.Provider> entry : externalData.getProviders().entrySet()) {
            RiskExternalDataProperties.Provider provider = entry.getValue();
            if (provider.isMockEnabled() && production) {
                throw rejected("risk.external-data.providers." + entry.getKey() + ".mock-enabled is forbidden in production");
            }
            if (!provider.isEnabled()) {
                continue;
            }
            String key = "risk.external-data.providers." + entry.getKey() + ".";
            requireText(provider.getPurpose(), key + "purpose");
            validateHttpsUrl(provider.getBaseUrl(), key + "base-url", production);
            requireText(provider.getApiKey(), key + "api-key");
            requirePositive(provider.getConnectTimeout(), key + "connect-timeout");
            requirePositive(provider.getRequestTimeout(), key + "request-timeout");
            if (provider.getCacheTtl() == null || provider.getCacheTtl().isNegative()) {
                throw rejected(key + "cache-ttl cannot be negative");
            }
            if (provider.getDailyQuota() < 0 || provider.getDailyBudget().signum() < 0) {
                throw rejected(key + "daily-quota or daily-budget cannot be negative");
            }
            if (provider.getFeeAmount() == null || provider.getFeeAmount().signum() < 0) {
                throw rejected(key + "fee-amount cannot be negative");
            }
            if (provider.getAlertThreshold() == null || provider.getAlertThreshold().signum() <= 0
                || provider.getAlertThreshold().compareTo(java.math.BigDecimal.ONE) > 0) {
                throw rejected(key + "alert-threshold must be in (0,1]");
            }
        }
    }

    private void validateModelService(boolean production) {
        requireDegradePath(modelService.getDegradePath(), "risk.model-service.degrade-path");
        if (modelService.isMockEnabled() && production) {
            throw rejected("risk.model-service.mock-enabled is forbidden in production");
        }
        if (!modelService.isEnabled()) {
            return;
        }
        requireText(modelService.getProvider(), "risk.model-service.provider");
        validateHttpsUrl(modelService.getBaseUrl(), "risk.model-service.base-url", production);
        requireText(modelService.getToken(), "risk.model-service.token");
        requirePositive(modelService.getConnectTimeout(), "risk.model-service.connect-timeout");
        requirePositive(modelService.getRequestTimeout(), "risk.model-service.request-timeout");
    }

    private void validateFraud(boolean production) {
        if (fraud.isMockEnabled() && production) {
            throw rejected("risk.fraud.mock-enabled is forbidden in production");
        }
        requireDegradePath(fraud.getDegradePath(), "risk.fraud.degrade-path");
        if (fraud.getDeviceRetentionDays() <= 0) {
            throw rejected("risk.fraud.device-retention-days must be positive");
        }
        if (fraud.getRelationMaxDepth() < 1 || fraud.getRelationMaxDepth() > 2) {
            throw rejected("risk.fraud.relation-max-depth must be 1 or 2");
        }
        if (fraud.getRelationMaxNodes() <= 0) {
            throw rejected("risk.fraud.relation-max-nodes must be positive");
        }
        if (!fraud.isEnabled() && (fraud.isDeviceFingerprintEnabled() || fraud.isBehaviorEventEnabled()
            || fraud.isRelationGraphEnabled() || fraud.isScriptStrategyEnabled())) {
            throw rejected("risk.fraud.enabled is required before enabling a fraud capability");
        }
        if (fraud.getInsiderWindowDays() <= 0) {
            throw rejected("risk.fraud.insider-window-days must be positive");
        }
        if (fraud.getInsiderMinSamples() <= 0) {
            throw rejected("risk.fraud.insider-min-samples must be positive");
        }
        if (fraud.getInsiderPassRateDeviationThreshold() == null
            || fraud.getInsiderPassRateDeviationThreshold().signum() < 0) {
            throw rejected("risk.fraud.insider-pass-rate-deviation-threshold cannot be negative");
        }
        if (fraud.getInsiderBadRateDeviationThreshold() == null
            || fraud.getInsiderBadRateDeviationThreshold().signum() < 0) {
            throw rejected("risk.fraud.insider-bad-rate-deviation-threshold cannot be negative");
        }
        if (fraud.getInsiderOffHoursStartHour() < 0 || fraud.getInsiderOffHoursStartHour() > 23
            || fraud.getInsiderOffHoursEndHour() < 0 || fraud.getInsiderOffHoursEndHour() > 23) {
            throw rejected("risk.fraud.insider-off-hours hour must be between 0 and 23");
        }
        if (fraud.getInsiderOffHoursMinCount() <= 0) {
            throw rejected("risk.fraud.insider-off-hours-min-count must be positive");
        }
        if (fraud.getInsiderConcentrationThreshold() == null
            || fraud.getInsiderConcentrationThreshold().signum() < 0
            || fraud.getInsiderConcentrationThreshold().compareTo(java.math.BigDecimal.ONE) > 0) {
            throw rejected("risk.fraud.insider-concentration-threshold must be in [0,1]");
        }
        if (fraud.getInsiderKeyFieldEditThreshold() <= 0) {
            throw rejected("risk.fraud.insider-key-field-edit-threshold must be positive");
        }
    }

    private void validateBlacklist(boolean production) {
        if (blacklist.isMockEnabled() && production) {
            throw rejected("risk.blacklist.mock-enabled is forbidden in production");
        }
        if (!blacklist.isPermanentApprovalRequired()) {
            throw rejected("risk.blacklist.permanent-approval-required cannot be disabled");
        }
        if (blacklist.getImportBatchSize() <= 0) {
            throw rejected("risk.blacklist.import-batch-size must be positive");
        }
        if (!blacklist.isEnabled() && (blacklist.isEvidenceEnabled() || blacklist.isImportEnabled()
            || blacklist.isScoringEnabled() || blacklist.isAutoExpireEnabled() || blacklist.isChallengeStepUpEnabled())) {
            throw rejected("risk.blacklist.enabled is required before enabling a blacklist capability");
        }
        if (blacklist.isScoringEnabled() && StringUtils.isBlank(blacklist.getScoringVersion())) {
            throw rejected("risk.blacklist.scoring-version is required when scoring is enabled");
        }
    }

    private void validatePostloan(boolean production) {
        if (postloan.isMockEnabled() && production) {
            throw rejected("risk.postloan.mock-enabled is forbidden in production");
        }
        if (!postloan.isEnabled() && (postloan.isConfigurableStrategyEnabled() || postloan.isAutoDispatchEnabled())) {
            throw rejected("risk.postloan.enabled is required before enabling a postloan capability");
        }
        if (postloan.isAutoDispatchEnabled() && !postloan.isConfigurableStrategyEnabled()) {
            throw rejected("risk.postloan.configurable-strategy-enabled is required before auto dispatch");
        }
        if (postloan.isAutoDispatchEnabled() && !postloan.isHighImpactApprovalRequired()) {
            throw rejected("risk.postloan.high-impact-approval-required cannot be disabled for auto dispatch");
        }
        if (postloan.getDispatchMaxAttempts() <= 0) {
            throw rejected("risk.postloan.dispatch-max-attempts must be positive");
        }
        requireNonNegative(postloan.getDispatchBackoff(), "risk.postloan.dispatch-backoff");
        requirePositive(postloan.getPendingAlertAfter(), "risk.postloan.pending-alert-after");
        if (postloan.getObservationDays() <= 0) {
            throw rejected("risk.postloan.observation-days must be positive");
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

    private static void validateHttpsUrl(String value, String key, boolean production) {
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
        if (production && !"https".equals(scheme) || !production && !Set.of("http", "https").contains(scheme)) {
            throw rejected(key + " scheme invalid");
        }
    }

    private static void requireDegradePath(String value, String key) {
        if (!DEGRADE_PATHS.contains(value == null ? "" : value.toUpperCase(Locale.ROOT))) {
            throw rejected(key + " must be FAIL/MANUAL/WAITING_DATA");
        }
    }

    private static void requirePositive(Duration value, String key) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw rejected(key + " must be positive");
        }
    }

    private static void requireNonNegative(Duration value, String key) {
        if (value == null || value.isNegative()) {
            throw rejected(key + " cannot be negative");
        }
    }

    private static void requireText(String value, String key) {
        if (StringUtils.isBlank(value)) {
            throw rejected(key + " is required");
        }
    }

    private static IllegalStateException rejected(String message) {
        return new IllegalStateException("Risk configuration rejected: " + message);
    }
}
