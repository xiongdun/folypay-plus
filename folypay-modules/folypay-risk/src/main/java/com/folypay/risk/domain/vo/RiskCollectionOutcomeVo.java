package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskCollectionOutcome;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 催收策略效果查询对象。 */
@Data
@AutoMapper(target = RiskCollectionOutcome.class)
public class RiskCollectionOutcomeVo implements Serializable {
    private Long outcomeId;
    private String eventId;
    private Long alertId;
    private Long actionId;
    private Long sampleId;
    private String strategyVersion;
    private String channel;
    private String customerGroup;
    private String collectionResult;
    private LocalDateTime promiseTime;
}
