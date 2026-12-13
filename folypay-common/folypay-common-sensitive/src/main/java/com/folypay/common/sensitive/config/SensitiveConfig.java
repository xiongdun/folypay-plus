package com.folypay.common.sensitive.config;

import com.folypay.common.sensitive.handler.SensitiveJsonFieldProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * 脱敏模块配置。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@AutoConfiguration
public class SensitiveConfig {

    /**
     * sensitive json field processor
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Bean
    public SensitiveJsonFieldProcessor sensitiveJsonFieldProcessor() {
        return new SensitiveJsonFieldProcessor();
    }

}
