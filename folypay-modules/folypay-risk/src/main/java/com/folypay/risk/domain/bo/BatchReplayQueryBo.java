package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 隔离环境历史批量回放查询与候选版本参数。 */
@Data
public class BatchReplayQueryBo implements Serializable {
    private LocalDateTime fromDecisionTime;
    private LocalDateTime toDecisionTime;
    private Long productId;
    private String channel;
    private String strategyVersion;
    private String candidateStrategyVersion;
    private String candidateStrategyDefinitionJson;
    private String candidateModelCode;
    private String candidateModelVersion;
    private String candidateModelType;
    private String candidateModelConfigJson;
    private String candidateModelEngineVersion;
    private Integer limit;
}
