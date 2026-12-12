package org.dromara.common.translation.config;

import org.dromara.common.translation.core.TranslationInterface;
import org.dromara.common.translation.core.handler.TranslationJsonFieldProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.List;

/**
 * 翻译模块配置类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@AutoConfiguration
public class TranslationConfig {

    /**
     * translation json field processor
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Bean
    public TranslationJsonFieldProcessor translationJsonFieldProcessor(List<TranslationInterface<?>> list) {
        return new TranslationJsonFieldProcessor(list);
    }

}
