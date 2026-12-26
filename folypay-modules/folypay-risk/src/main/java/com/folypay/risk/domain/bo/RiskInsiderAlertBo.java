package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 内部勾结风险预警查询条件。
 */
@Data
public class RiskInsiderAlertBo implements Serializable {

    private String alertNo;
    private String alertType;
    private String subjectType;
    private String subjectRefHash;
    private String alertLevel;
    private String alertStatus;
    private String reviewStatus;
    private Long assigneeId;
    private LocalDateTime beginTime;
    private LocalDateTime endTime;
}
