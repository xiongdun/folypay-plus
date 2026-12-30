package com.folypay.mcpdb;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;

/**
 * 数据库只读查询 MCP 服务
 *
 * @author xiongdun
 * @since 2026/12/29
 */
@SpringBootApplication
public class McpDbApplication {

    /**
     * main
     *
     * @author xiongdun
     * @since 2026/12/29
     */
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(McpDbApplication.class);
        application.setApplicationStartup(new BufferingApplicationStartup(2048));
        application.run(args);
        System.out.println("(♥◠‿◠)ﾉﾞ  MCP 数据库查询服务启动成功   ლ(´ڡ`ლ)ﾞ  ");
    }
}
