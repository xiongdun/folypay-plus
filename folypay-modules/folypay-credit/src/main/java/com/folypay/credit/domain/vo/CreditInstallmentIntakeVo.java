package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 分期正式提交内部查询视图。 */
@Data
@AutoMapper(target = com.folypay.credit.domain.CreditInstallmentIntake.class)
public class CreditInstallmentIntakeVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long intakeId;
    private String requestId;
    private Long applyId;
    private String mallOrderNo;
    private Long customerId;
}
