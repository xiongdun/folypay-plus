package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/** 人工复审队列积压与分派分布。 */
@Data
public class ReviewBacklogVo implements Serializable {
    private long pendingCount;
    private long longestWaitMinutes;
    private boolean backlogAlert;
    private long countThreshold;
    private long waitThresholdMinutes;
    private Map<String, Long> assigneeDistribution = new LinkedHashMap<>();
    private Map<String, Long> statusDistribution = new LinkedHashMap<>();
}
