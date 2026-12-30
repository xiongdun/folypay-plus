package com.folypay.mall.store.service;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/** 内部门店流程配置。 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.store")
public class StoreWorkbenchProperties {
    private String employeeChannel = "INTERNAL";
    private Duration ticketTtl = Duration.ofMinutes(10);
    private Duration uploadSessionTtl = Duration.ofMinutes(30);
    private boolean vinImageRequired = false;
    private List<String> requiredImages = List.of("STAMP", "FRONT", "REAR", "LEFT", "RIGHT");
    /** 轻量代客下单配置；assisted-order.enabled=false 时保留旧代客表单行为。 */
    private AssistedOrderProperties assistedOrder = new AssistedOrderProperties();
    /** 概览统计业务时区。 */
    private String businessZoneId = "America/Mexico_City";
    /** Foly Pay 办理链接前缀，链接只携带订单号。 */
    private String claimBaseUrl = "https://folypay.example/shop/purchase/credit/";
    /** Foly Pay 下载地址（原型二维码目标）。 */
    private String appDownloadUrl = "https://folypay.example/app";
    /** 代客分期草稿暂存默认期数（客户选定方案前）。 */
    private int assistedDefaultTerm = 12;

    public boolean isAssistedOrderEnabled() {
        return assistedOrder == null || assistedOrder.isEnabled();
    }

    public void setAssistedOrderEnabled(boolean enabled) {
        if (assistedOrder == null) {
            assistedOrder = new AssistedOrderProperties();
        }
        assistedOrder.setEnabled(enabled);
    }

    @Data
    public static class AssistedOrderProperties {
        private boolean enabled = true;
    }
}
