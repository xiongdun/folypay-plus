package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** 名单贡献统计。 */
@Data
public class ListContributionVo implements Serializable {
    private String subjectType;
    private String sourceType;
    private long hitCount;
    private long activeHitCount;
    private long distinctSubjects;
    private BigDecimal subsequentBadRate = BigDecimal.ZERO;
    private Map<String, Long> hitTypeDistribution = new LinkedHashMap<>();
}
