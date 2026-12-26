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

    /** 真实供应商标识；非生产Mock由sys_config动态开关选择，不读取此配置。 */
    private String provider;
    private List<String> requiredVerificationTypes = new ArrayList<>(List.of("OCR", "LIVENESS", "FACE_MATCH"));
    private String requiredConsentType = "IDENTITY_VERIFICATION";
    /** 人脸通过阈值，不提供隐式放行默认值。 */
    private BigDecimal faceThreshold;
    private BigDecimal livenessThreshold;
    /** 阈值上方边界区间宽度，区间内结果转人工复核，0表示关闭边界区间。 */
    private BigDecimal faceBoundaryMargin = BigDecimal.ZERO;
    private BigDecimal livenessBoundaryMargin = BigDecimal.ZERO;
    private String thresholdVersion;
    private Duration evidenceUrlTtl = Duration.ofMinutes(5);
    private Duration evidenceRetention = Duration.ofDays(30);
    private Kynect kynect = new Kynect();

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
