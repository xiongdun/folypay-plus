package org.dromara.auth;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;

/**
 * 认证授权中心
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@EnableDubbo
@SpringBootApplication
public class FolyPayAuthApplication {
    /**
     * main
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(FolyPayAuthApplication.class);
        application.setApplicationStartup(new BufferingApplicationStartup(2048));
        application.run(args);
        System.out.println("(♥◠‿◠)ﾉﾞ  认证授权中心启动成功   ლ(´ڡ`ლ)ﾞ  ");
    }
}
