package org.dromara.common.json.config;

import org.dromara.common.json.enhance.JsonFieldProcessor;
import org.dromara.common.json.enhance.JsonValueEnhancer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * 响应增强核心配置。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@AutoConfiguration
public class JsonEnhancementConfig {

    /**
     * json value enhancer
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Bean
    public JsonValueEnhancer jsonValueEnhancer(JsonMapper jsonMapper, List<JsonFieldProcessor> processors) {
        return new JsonValueEnhancer(jsonMapper, processors);
    }

}
