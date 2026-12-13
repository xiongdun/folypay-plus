package com.folypay.common.job.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * SnailJobServerProperties 类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@ConfigurationProperties(prefix = "snail-job.server")
public class SnailJobServerProperties {

    private String serverName;

    private String port;

}
