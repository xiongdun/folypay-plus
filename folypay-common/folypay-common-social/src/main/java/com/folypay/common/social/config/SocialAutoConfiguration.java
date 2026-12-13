package com.folypay.common.social.config;

import me.zhyd.oauth.cache.AuthStateCache;
import com.folypay.common.social.config.properties.SocialProperties;
import com.folypay.common.social.utils.AuthRedisStateCache;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Social 配置属性
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@AutoConfiguration
@EnableConfigurationProperties(SocialProperties.class)
public class SocialAutoConfiguration {

    /**
     * auth state cache
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Bean
    public AuthStateCache authStateCache() {
        return new AuthRedisStateCache();
    }

}
