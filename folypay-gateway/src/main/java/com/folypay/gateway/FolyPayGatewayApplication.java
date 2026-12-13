package com.folypay.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;

/**
 * 网关启动程序
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@SpringBootApplication
public class FolyPayGatewayApplication {

    /**
     * main
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(FolyPayGatewayApplication.class);
        application.setApplicationStartup(new BufferingApplicationStartup(2048));
        application.run(args);
        System.out.println("(♥◠‿◠)ﾉﾞ  MVC网关启动成功   ლ(´ڡ`ლ)ﾞ  ");
    }

}
