package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模型监控快照 risk_model_monitor_snapshot(按版本与窗口幂等)。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_model_monitor_snapshot")
public class RiskModelMonitorSnapshot extends BaseEntity {

    @TableId(value = "snapshot_id")
    private Long snapshotId;

    private Long modelId;

    private Long modelVersionId;

    private String modelCode;

    private String modelVersion;

    /** 窗口类型(DAILY WEEKLY MONTHLY) */
    private String windowType;

    private LocalDateTime windowStartTime;

    private LocalDateTime windowEndTime;

    private Long sampleCount;

    private Long matureSampleCount;

    private BigDecimal psi;

    private BigDecimal ks;

    private BigDecimal auc;

    private BigDecimal calibration;

    /** 告警级别(NORMAL WARN BREACH) */
    private String alertLevel;

    private String metricsJson;

    private String reportUri;

    private String remark;

    @TableLogic
    private String delFlag;
}
