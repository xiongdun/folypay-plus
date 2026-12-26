package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 版本化指标定义 risk_metric_definition。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_metric_definition")
public class RiskMetricDefinition extends BaseEntity {
    @TableId("definition_id")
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
    @TableLogic
    private String delFlag;
}
