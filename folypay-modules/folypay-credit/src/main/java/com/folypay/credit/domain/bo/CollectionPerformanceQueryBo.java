package com.folypay.credit.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 催收绩效与下钻查询条件。 */
@Data
public class CollectionPerformanceQueryBo implements Serializable {
    private LocalDateTime fromTime;
    private LocalDateTime toTime;
    /** 统计维度：COLLECTOR催收员 TEAM团队 AGENCY委外机构 */
    private String dimension = "COLLECTOR";
    private String agingBucket;
    private String ownerType;
}
