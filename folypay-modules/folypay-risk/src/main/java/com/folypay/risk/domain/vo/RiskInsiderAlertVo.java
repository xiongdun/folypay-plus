package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 内部勾结风险预警列表对象。
 */
@Data
public class RiskInsiderAlertVo implements Serializable {

    private Long alertId;
    private String alertNo;
    private String alertType;
    private String subjectType;
    private String subjectKey;
    private String subjectRefHash;
    private String storeRefHash;
    private String employeeRefHash;
    private String alertLevel;
    private String alertStatus;
    private String reviewStatus;
    private Long assigneeId;
    private String assigneeName;
    private LocalDateTime windowStartTime;
    private LocalDateTime windowEndTime;
    private Integer handledCount;
    private Integer passCount;
    private Integer badDebtCount;
    private BigDecimal passRate;
    private BigDecimal badDebtRate;
    private BigDecimal peerPassRate;
    private BigDecimal peerBadDebtRate;
    private BigDecimal passRateDeviation;
    private BigDecimal badDebtRateDeviation;
    private Integer offHoursCount7d;
    private BigDecimal customerConcentrationRatio;
    private Integer keyFieldEditCount;
    private LocalDateTime firstDetectedTime;
    private LocalDateTime lastDetectedTime;
    private LocalDateTime claimTime;
    private LocalDateTime reviewTime;
    private LocalDateTime closedTime;
    private String reviewResult;
    private String reviewOpinion;
}
