package org.dromara.snailai;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Snail AI Server 启动程序
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@SpringBootApplication
public class SnailAiServerApplication {

    /**
     * Snail AI 服务启动入口。
     *
     * @param args 启动参数
     * @author xiongdun
     * @since 2026/12/12
     */
    public static void main(String[] args) {
        com.aizuda.snail.ai.starter.SnailAiApplication.main(args);
    }

}
