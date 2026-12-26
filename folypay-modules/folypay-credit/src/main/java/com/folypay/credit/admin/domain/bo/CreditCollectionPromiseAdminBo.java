package com.folypay.credit.admin.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 催收承诺后台维护命令。 */
@Data
public class CreditCollectionPromiseAdminBo implements Serializable {
    private Long promiseId;
    private Long caseId;
    private Long loanContractId;
    private Long customerId;
    private LocalDate promiseDate;
    private BigDecimal promiseAmount;
    private String contactChannel;
    private String collectorId;
    private String operator;
    private String reason;
    private BigDecimal repaidAmount;
    private LocalDateTime paidTime;
}
