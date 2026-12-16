package com.folypay.risk.domain.vo;

import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.risk.domain.RiskAlert;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 风险预警查询对象。 */
@Data
@AutoMapper(target = RiskAlert.class)
public class RiskAlertVo implements Serializable {
    private Long alertId;
    private String alertNo;
    private String sourceEventId;
    private Long customerId;
    private Long loanContractId;
    private String strategyVersion;
    private String alertType;
    private String alertLevel;
    private String alertStatus;
    private BigDecimal behaviorScore;
    @Sensitive(strategy = SensitiveStrategy.CLEAR_TO_NULL, perms = "risk:alert:sensitive")
    private String evidenceData;
    private String levelHistory;
    private String statusHistory;
    private LocalDateTime firstAlertTime;
    private LocalDateTime lastAlertTime;
    private LocalDateTime closedTime;
}
