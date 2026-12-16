package com.folypay.risk.core.evidence;

import com.folypay.risk.core.model.ScorecardModelExecutor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * 回放可用的纯模型执行器，不注册任何外部数据源调用 Bean。
 */
@Configuration(proxyBeanMethods = false)
public class RiskReplayConfiguration {

    /** 注册已有评分卡执行器供历史模型版本回放使用。 */
    @Bean
    public ScorecardModelExecutor scorecardModelExecutor(JsonMapper jsonMapper) {
        return new ScorecardModelExecutor(jsonMapper);
    }
}
