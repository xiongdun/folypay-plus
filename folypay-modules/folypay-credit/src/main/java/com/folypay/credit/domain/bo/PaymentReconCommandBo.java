package com.folypay.credit.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 对账申请、复核或人工核对结论的稳定命令号与脱敏说明。 */
@Data
public class PaymentReconCommandBo {
    @NotBlank
    @Size(max = 128)
    private String requestId;
    private Boolean approved;
    @Size(max = 800)
    private String note;
}
