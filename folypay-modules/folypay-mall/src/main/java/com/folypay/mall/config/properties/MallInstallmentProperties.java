package com.folypay.mall.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 商城分期联动配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.installment")
public class MallInstallmentProperties {

    /**
     * 客户分期旅程配置。
     */
    private Journey journey = new Journey();

    /**
     * 客户旅程新单开关;默认关闭,不影响已受理订单的查询和恢复。
     */
    @Data
    public static class Journey {
        private boolean enabled;
    }
}
