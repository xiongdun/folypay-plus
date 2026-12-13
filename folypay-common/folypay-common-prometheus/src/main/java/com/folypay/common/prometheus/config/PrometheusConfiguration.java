package com.folypay.common.prometheus.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;

/**
 * prometheus 配置
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@AutoConfiguration
public class PrometheusConfiguration {

    /**
     * configurer
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Bean
    public MeterRegistryCustomizer<MeterRegistry> configurer(@Value("${spring.application.name}") String applicationName) {
        return (registry) -> registry.config().commonTags("application", applicationName);
    }

}
