package com.folypay.mall.integration.foal.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** FOAL 渠道配置；默认关闭，所有环境差异由 Nacos 环境变量注入。 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.integration.foal")
public class FoalIntegrationProperties {

    private boolean enabled;
    private boolean newOrdersEnabled;
    private boolean createOrderMock;
    private String configVersion;
    private String environment;
    private String baseUrl;
    private String clientId;
    private String clientSecret;
    private Duration connectTimeout = Duration.ofSeconds(10);
    private Duration readTimeout = Duration.ofSeconds(30);
    private OAuth2 oauth2 = new OAuth2();
    private Paths paths = new Paths();
    private Sync sync = new Sync();
    private Callback callback = new Callback();
    private Reconcile reconcile = new Reconcile();

    @Data
    public static class OAuth2 {
        private String clientId;
        private String clientSecret;
    }

    @Data
    public static class Paths {
        private String productList;
        private String storeList;
        private String distributorList;
        private String staffLogin;
        private String createOrder;
        private String queryOrder;
        private String deliverOrder;
        private String vehicleInfo;
        private String dailyStatistics;
        private String oauthAuthorize;
        private String oauthExchange;
        private String contractNotify;
        private String deliveryNotify;
    }

    @Data
    public static class Sync {
        private int pageSize = 100;
        private int maxPages = 1000;
    }

    @Data
    public static class Callback {
        private String channelCode;
        private String apiKey;
        private String signSecret;
        private Duration timestampWindow = Duration.ofMinutes(5);
        private boolean requireHttps = true;
    }

    @Data
    public static class Reconcile {
        private String zoneId;
        private int batchSize = 100;
        private int maxRetryCount = 20;
    }
}
