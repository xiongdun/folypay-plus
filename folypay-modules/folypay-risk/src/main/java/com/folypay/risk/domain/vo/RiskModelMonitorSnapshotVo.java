package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 模型监控快照视图对象。 */
@Data
public class RiskModelMonitorSnapshotVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long snapshotId;
    private Long modelId;
    private Long modelVersionId;
    private String modelCode;
    private String modelVersion;
    private String windowType;
    private LocalDateTime windowStartTime;
    private LocalDateTime windowEndTime;
    private Long sampleCount;
    private Long matureSampleCount;
    private BigDecimal psi;
    private BigDecimal ks;
    private BigDecimal auc;
    private BigDecimal calibration;
    private String alertLevel;
    private String metricsJson;
    private String reportUri;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
