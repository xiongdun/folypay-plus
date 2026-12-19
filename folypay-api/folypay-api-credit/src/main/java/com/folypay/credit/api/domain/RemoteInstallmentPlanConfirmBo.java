package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 分期方案版本确认命令。 */
@Data
public class RemoteInstallmentPlanConfirmBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String confirmationRequestId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long customerId;
    private String planId;
    private Integer planVersion;
}
