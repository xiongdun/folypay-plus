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
    private boolean vinImageRequired = true;
    private List<String> requiredImages = List.of("STAMP", "FRONT", "REAR", "LEFT", "RIGHT");
}
