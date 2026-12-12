package org.dromara.snailjob;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * SnailJob Server 启动程序
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@SpringBootApplication
public class SnailJobServerApplication {

    /**
     * main
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static void main(String[] args) {
        SpringApplication.run(com.aizuda.snailjob.server.SnailJobServerApplication.class, args);
    }

}
