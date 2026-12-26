package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 门店与员工经手申请事实记录命令。
 */
@Data
public class RiskInsiderFactBo implements Serializable {

    private Long decisionId;
    private Long applyId;
    private Long customerId;
    private String sceneCode;
    private Long productId;
    private String storeId;
    private String storeNo;
    private String storeName;
    private String employeeId;
    private String employeeNo;
    private String employeeName;
    private String salespersonId;
    private String salespersonName;
    private LocalDateTime operateTime;
    private String decisionResult;
    private String finalFlag;
    private String passFlag;
    private BigDecimal approvedAmount;
    private String outcomeStatus;
    private String overdueFlag;
    private String badDebtFlag;
    private String offHoursFlag;
    private Integer keyFieldEditCount;
    private String batchKey;
    private String source;
}
