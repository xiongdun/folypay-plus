package org.dromara.risk;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;

/**
 * 风控服务
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@EnableDubbo
@SpringBootApplication
public class FolyPayRiskApplication {
    /**
     * main
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(FolyPayRiskApplication.class);
        application.setApplicationStartup(new BufferingApplicationStartup(2048));
        application.run(args);
        System.out.println("(♥◠‿◠)ﾉﾞ  风控服务模块启动成功   ლ(´ڡ`ლ)ﾞ  ");
    }
}
