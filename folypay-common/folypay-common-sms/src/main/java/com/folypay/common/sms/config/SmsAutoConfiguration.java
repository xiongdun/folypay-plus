package com.folypay.common.sms.config;

import com.folypay.common.redis.config.RedisConfiguration;
import com.folypay.common.sms.core.dao.PlusSmsDao;
import com.folypay.common.sms.handler.SmsExceptionHandler;
import org.dromara.sms4j.api.dao.SmsDao;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 短信配置类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@AutoConfiguration(after = {RedisConfiguration.class})
public class SmsAutoConfiguration {

    /**
     * sms dao
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Primary
    @Bean
    public SmsDao smsDao() {
        return new PlusSmsDao();
    }

    /**
     * 异常处理器
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Bean
    public SmsExceptionHandler smsExceptionHandler() {
        return new SmsExceptionHandler();
    }

}
