package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 风险决策版本信息
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Data
public class RemoteRiskDecisionVersion implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 策略版本
     */
    private String strategyVersion;

    /**
     * 策略发布ID
     */
    private Long releaseId;

    /**
     * 变量集版本
     */
    private String variableSetVersion;

    /**
     * 离线数据版本
     */
    private String offlineDataVersion;

    /**
     * 决策引擎版本
     */
    private String engineVersion;

    /**
     * 规则制品版本
     */
    private String ruleArtifactVersion;

    /**
     * 模型编码与模型版本的对应关系，多模型分别记录
     */
    private Map<String, String> modelVersions = new LinkedHashMap<>();

}
