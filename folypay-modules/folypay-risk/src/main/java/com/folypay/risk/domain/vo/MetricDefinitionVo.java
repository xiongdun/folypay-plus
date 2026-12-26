package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 指标定义版本视图。 */
@Data
public class MetricDefinitionVo implements Serializable {
    private Long definitionId;
    private String metricCode;
    private String metricName;
    private Integer versionNo;
    private String windowType;
    private Integer windowDays;
    private String definitionJson;
    private String definitionHash;
    private String dataSource;
    private String status;
    private LocalDateTime effectiveTime;
    private String changeNote;
    private LocalDateTime createTime;
}
