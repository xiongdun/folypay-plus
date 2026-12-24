package com.folypay.credit.core.identity;

import com.folypay.system.api.RemoteConfigService;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

/** 身份验证Mock动态开关，以系统参数为准；读取失败时保持关闭。 */
@Slf4j
@Component
public class IdentityMockSwitch {

    public static final String CONFIG_KEY = "credit.identity.mock.enabled";

    @DubboReference(check = false, timeout = 1500, retries = 0)
    private RemoteConfigService remoteConfigService;

    public boolean enabled() {
        if (remoteConfigService == null) {
            return false;
        }
        try {
            String value = remoteConfigService.getConfigValue(CONFIG_KEY);
            return value != null && Boolean.parseBoolean(value.trim());
        } catch (RuntimeException exception) {
            log.warn("读取身份验证Mock开关失败,按关闭处理: {}", exception.getMessage());
            return false;
        }
    }
}
