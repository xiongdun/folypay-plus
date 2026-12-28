package com.folypay.credit.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.DateTimeException;
import java.time.ZoneId;

/** 版本化授信方案确认与签署期限配置。 */
@Data
@Component
@ConfigurationProperties(prefix = "credit.offer")
public class CreditOfferProperties {

    /** 客户核对并确认方案的期限（分钟）。 */
    private long confirmationValidityMinutes = 30;

    /** 客户确认后完成合同签署的独立期限（分钟）。 */
    private long signingValidityMinutes = 30;

    /** 新方案生成和展示有效期使用的业务时区。 */
    private String zoneId = "America/Mexico_City";

    public Duration confirmationValidity() {
        return Duration.ofMinutes(positive(confirmationValidityMinutes, "confirmation-valid-minutes"));
    }

    public Duration signingValidity() {
        return Duration.ofMinutes(positive(signingValidityMinutes, "signing-valid-minutes"));
    }

    public ZoneId zone() {
        try {
            return ZoneId.of(zoneId);
        } catch (DateTimeException | NullPointerException exception) {
            throw new IllegalStateException("credit.offer.zone-id配置无效: " + zoneId, exception);
        }
    }

    private long positive(long value, String name) {
        if (value <= 0) {
            throw new IllegalStateException("credit.offer." + name + "必须大于0");
        }
        return value;
    }
}
