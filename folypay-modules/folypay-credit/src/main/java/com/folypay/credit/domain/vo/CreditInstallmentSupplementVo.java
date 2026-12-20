package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 客户补件事实内部查询视图。 */
@Data
@AutoMapper(target = com.folypay.credit.domain.CreditInstallmentSupplement.class)
public class CreditInstallmentSupplementVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long supplementId;
    private String requestId;
    private Long applyId;
    private Long riskDecisionId;
    private String itemCode;
    private String status;
}
