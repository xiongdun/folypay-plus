package com.folypay.mall.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 商城线上线下成交流程配置。新入口默认关闭，不影响历史订单。
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.purchase")
public class MallPurchaseProperties {

    /** 是否启用新流程入口。 */
    private boolean enabled;

    /** 仅本地和验收环境使用的线上全款 Mock 渠道开关；默认关闭。 */
    private boolean mockOnlineEnabled;

    /** 一次性到店凭证有效期。 */
    private Duration visitPassTtl = Duration.ofMinutes(10);

    /** 已启用的到店核验方式；第一版只默认启用员工核验。 */
    private List<String> enabledArrivalMethods = new ArrayList<>(List.of("STAFF_CODE"));
}
