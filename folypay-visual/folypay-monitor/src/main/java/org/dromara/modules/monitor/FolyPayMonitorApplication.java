package org.dromara.modules.monitor;

import de.codecentric.boot.admin.server.config.EnableAdminServer;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 监控中心
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@EnableAdminServer
@SpringBootApplication
public class FolyPayMonitorApplication {
    /**
     * main
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static void main(String[] args) {
        SpringApplication.run(FolyPayMonitorApplication.class, args);
        System.out.println("(♥◠‿◠)ﾉﾞ  监控中心启动成功   ლ(´ڡ`ლ)ﾞ  ");
    }
}
