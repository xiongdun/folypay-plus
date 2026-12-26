package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 资产质量指标查询条件。 */
@Data
public class AssetQualityQueryBo implements Serializable {
    private LocalDateTime fromDecisionTime;
    private LocalDateTime toDecisionTime;
    private LocalDateTime asOfTime;
    private Long productId;
    private String strategyVersion;
}
