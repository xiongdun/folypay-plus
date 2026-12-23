package com.folypay.mall.integration.foal.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.time.Duration;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 启动时成组校验 FOAL 配置，禁止静默回退到旧地址或空凭证。 */
@Component
public class FoalConfigurationValidator implements InitializingBean {

    private static final Set<String> LEGACY_HOSTS = Set.of(
        "test-open-api.foalcar.com", "test-message-api.foalcar.com");

    private final FoalIntegrationProperties properties;

    public FoalConfigurationValidator(FoalIntegrationProperties properties) {
        this.properties = properties;
    }

    @Override
    public void afterPropertiesSet() {
        validate();
    }

    /** 校验完整配置组；异常只包含配置键，不包含凭证值。 */
    public void validate() {
        boolean production = isProduction();
        if (production && properties.isCreateOrderMock()) {
            throw invalid("create-order-mock", "生产环境禁止 Mock");
        }
        if (!properties.isEnabled()) {
            if (properties.isNewOrdersEnabled()) {
                throw invalid("new-orders-enabled", "渠道关闭时不能开放新单");
            }
            return;
        }
        requireText(properties.getConfigVersion(), "config-version");
        requireText(properties.getEnvironment(), "environment");
        validateBaseUrl(production);
        requireText(properties.getClientId(), "client-id");
        requireText(properties.getClientSecret(), "client-secret");
        requireText(properties.getOauth2().getClientId(), "oauth2.client-id");
        requireText(properties.getOauth2().getClientSecret(), "oauth2.client-secret");
        positive(properties.getConnectTimeout(), "connect-timeout");
        positive(properties.getReadTimeout(), "read-timeout");
        validatePaths();
        if (properties.getSync().getPageSize() < 1 || properties.getSync().getPageSize() > 500) {
            throw invalid("sync.page-size", "必须在 1 到 500 之间");
        }
        if (properties.getSync().getMaxPages() < 1) {
            throw invalid("sync.max-pages", "必须为正数");
        }
        requireText(properties.getCallback().getChannelCode(), "callback.channel-code");
        requireText(properties.getCallback().getApiKey(), "callback.api-key");
        requireText(properties.getCallback().getSignSecret(), "callback.sign-secret");
        positive(properties.getCallback().getTimestampWindow(), "callback.timestamp-window");
        if (production && !properties.getCallback().isRequireHttps()) {
            throw invalid("callback.require-https", "生产环境禁止关闭 HTTPS 校验");
        }
        requireText(properties.getReconcile().getZoneId(), "reconcile.zone-id");
        try {
            ZoneId.of(properties.getReconcile().getZoneId());
        } catch (RuntimeException exception) {
            throw invalid("reconcile.zone-id", "不是有效时区");
        }
        if (properties.getReconcile().getBatchSize() < 1 || properties.getReconcile().getMaxRetryCount() < 1) {
            throw invalid("reconcile", "批大小和重试次数必须为正数");
        }
    }

    private void validateBaseUrl(boolean production) {
        requireText(properties.getBaseUrl(), "base-url");
        try {
            URI uri = URI.create(properties.getBaseUrl());
            if (!uri.isAbsolute() || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null) {
                throw invalid("base-url", "必须为无凭证、查询和片段的绝对地址");
            }
            if (LEGACY_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT))) {
                throw invalid("base-url", "不得复用旧默认地址");
            }
            if (production && !"https".equalsIgnoreCase(uri.getScheme())) {
                throw invalid("base-url", "生产环境必须使用 HTTPS");
            }
        } catch (IllegalArgumentException exception) {
            throw invalid("base-url", "地址格式错误");
        }
    }

    private void validatePaths() {
        Map<String, String> paths = new LinkedHashMap<>();
        paths.put("product-list", properties.getPaths().getProductList());
        paths.put("store-list", properties.getPaths().getStoreList());
        paths.put("distributor-list", properties.getPaths().getDistributorList());
        paths.put("staff-login", properties.getPaths().getStaffLogin());
        paths.put("create-order", properties.getPaths().getCreateOrder());
        paths.put("query-order", properties.getPaths().getQueryOrder());
        paths.put("deliver-order", properties.getPaths().getDeliverOrder());
        paths.put("vehicle-info", properties.getPaths().getVehicleInfo());
        paths.put("daily-statistics", properties.getPaths().getDailyStatistics());
        paths.put("oauth-authorize", properties.getPaths().getOauthAuthorize());
        paths.put("oauth-exchange", properties.getPaths().getOauthExchange());
        paths.put("contract-notify", properties.getPaths().getContractNotify());
        paths.put("delivery-notify", properties.getPaths().getDeliveryNotify());
        paths.forEach((name, path) -> {
            requireText(path, "paths." + name);
            if (!path.startsWith("/") || path.contains("..") || path.contains("?") || path.contains("#")) {
                throw invalid("paths." + name, "必须为安全的绝对相对路径");
            }
        });
        if (!properties.getPaths().getVehicleInfo().endsWith("/")) {
            throw invalid("paths.vehicle-info", "必须以 / 结尾以追加编码后的 VIN");
        }
    }

    private boolean isProduction() {
        String environment = properties.getEnvironment();
        if (!StringUtils.hasText(environment)) {
            return false;
        }
        String value = environment.trim().toLowerCase(Locale.ROOT);
        return "prod".equals(value) || "production".equals(value);
    }

    private static void positive(Duration value, String key) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw invalid(key, "必须为正时长");
        }
    }

    private static void requireText(String value, String key) {
        if (!StringUtils.hasText(value)) {
            throw invalid(key, "启用时必填");
        }
    }

    private static FoalConfigurationException invalid(String key, String message) {
        return new FoalConfigurationException("mall.integration.foal." + key + ": " + message);
    }

    /** 脱敏配置异常。 */
    public static class FoalConfigurationException extends IllegalStateException {
        public FoalConfigurationException(String message) {
            super(message);
        }
    }
}
