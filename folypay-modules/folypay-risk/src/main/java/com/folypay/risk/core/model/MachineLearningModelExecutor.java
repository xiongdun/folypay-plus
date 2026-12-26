package com.folypay.risk.core.model;

import com.folypay.risk.config.properties.RiskModelServiceProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * 机器学习模型服务执行器：通过已批准的远程在线模型服务执行模型契约。
 */
@Component
public class MachineLearningModelExecutor extends RemoteModelServiceExecutor {

    public static final String MODEL_TYPE = "ML_SERVICE";

    public MachineLearningModelExecutor(RiskModelServiceProperties properties, JsonMapper jsonMapper) {
        super(properties, jsonMapper, MODEL_TYPE);
    }
}
