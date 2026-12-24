package com.folypay.mall.config.properties;

import com.folypay.common.core.exception.ServiceException;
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
     * 分期授信产品ID，发起进件前必须配置为正数。
     */
    private Long productId;

    /**
     * 客户分期旅程配置。
     */
    private Journey journey = new Journey();

    /**
     * 获取已配置的分期授信产品ID，缺失或非正数时拒绝进件。
     */
    public Long requireProductId() {
        if (productId == null || productId <= 0) {
            throw new ServiceException("未配置有效的分期授信产品ID: mall.installment.product-id");
        }
        return productId;
    }

    /**
     * 客户旅程新单开关;默认关闭,不影响已受理订单的查询和恢复。
     */
    @Data
    public static class Journey {
        private boolean enabled;
    }
}
