package com.folypay.risk.core.model;

import com.folypay.risk.config.properties.RiskModelServiceProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * PMML 模型服务执行器：通过已批准的远程模型服务执行 PMML 制品契约。
 */
@Component
public class PmmlModelExecutor extends RemoteModelServiceExecutor {

    public static final String MODEL_TYPE = "PMML";

    public PmmlModelExecutor(RiskModelServiceProperties properties, JsonMapper jsonMapper) {
        super(properties, jsonMapper, MODEL_TYPE);
    }

    @Override
    protected void assertTypeEnabled() {
        if (!properties().isPmmlEnabled()) {
            throw new ModelConfigurationException("PMML 模型服务未启用，拒绝执行");
        }
    }
}
