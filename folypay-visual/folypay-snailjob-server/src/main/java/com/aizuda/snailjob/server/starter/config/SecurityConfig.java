package com.aizuda.snailjob.server.starter.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 权限安全配置
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Configuration
public class SecurityConfig {

    @Value("${spring.cloud.nacos.discovery.metadata.username}")
    private String username;
    @Value("${spring.cloud.nacos.discovery.metadata.userpassword}")
    private String password;

    /**
     * actuator filter registration bean
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Bean
    public FilterRegistrationBean<ActuatorAuthFilter> actuatorFilterRegistrationBean() {
        FilterRegistrationBean<ActuatorAuthFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(new ActuatorAuthFilter(username, password));
        registrationBean.addUrlPatterns("/actuator", "/actuator/*");
        return registrationBean;
    }

}
