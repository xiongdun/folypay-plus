package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 新增指标定义版本参数。 */
@Data
public class MetricDefinitionBo implements Serializable {
    private String metricCode;
    private String metricName;
    private Integer versionNo;
    private String windowType;
    private Integer windowDays;
    private String definitionJson;
    private String dataSource;
    private LocalDateTime effectiveTime;
    private String changeNote;
}
