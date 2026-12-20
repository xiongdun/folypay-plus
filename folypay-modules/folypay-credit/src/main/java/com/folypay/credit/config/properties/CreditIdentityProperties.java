package com.folypay.credit.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** 身份验证产品要求、显式阈值和敏感证据访问约束。 */
@Data
@Component
@ConfigurationProperties(prefix = "credit.identity")
public class CreditIdentityProperties {

    /** 不提供默认供应商；非生产只可显式配置mock。 */
    private String provider;
    private List<String> requiredVerificationTypes = new ArrayList<>(List.of("OCR", "LIVENESS", "FACE_MATCH"));
    private String requiredConsentType = "IDENTITY_VERIFICATION";
    /** 人脸通过阈值，不提供隐式放行默认值。 */
    private BigDecimal faceThreshold;
    private BigDecimal livenessThreshold;
    private String thresholdVersion;
    private Duration evidenceUrlTtl = Duration.ofMinutes(5);
    private Duration evidenceRetention = Duration.ofDays(30);
    private Mock mock = new Mock();
    private Kynect kynect = new Kynect();

    /** 仅由非生产显式Mock读取。 */
    @Data
    public static class Mock {
        /** 默认处理中，避免未配置结果时模拟通过。 */
        private String result = "PROCESSING";
        private BigDecimal score = new BigDecimal("0.80");
    }

    /** Kynect / ChromaLive 显式配置；凭据只允许由环境变量注入。 */
    @Data
    public static class Kynect {
        private String baseUrl;
        private String accountId;
        private String appKey;
        private String chromaAccountId;
        private String chromaAppKey;
        private String returnUrl;
        private String lang = "es";
        private int orientationMode;
        private boolean signIncludeAllParams = true;
        private Duration connectTimeout = Duration.ofSeconds(5);
        private Duration requestTimeout = Duration.ofSeconds(20);
        private Duration tokenTtl = Duration.ofMinutes(55);
        private Long tokenRefreshSkewSeconds = 120L;
    }
}
