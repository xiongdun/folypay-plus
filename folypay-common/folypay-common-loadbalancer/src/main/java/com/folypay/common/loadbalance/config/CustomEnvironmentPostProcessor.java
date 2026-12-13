package com.folypay.common.loadbalance.config;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * dubbo自定义负载均衡配置注入
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class CustomEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    /**
     * post process environment
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        System.setProperty("dubbo.consumer.loadbalance", "customDubboLoadBalancer");
    }

    /**
     * get order
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

}
