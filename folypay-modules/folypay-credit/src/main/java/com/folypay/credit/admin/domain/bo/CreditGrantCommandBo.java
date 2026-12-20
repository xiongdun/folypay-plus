package com.folypay.credit.admin.domain.bo;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.io.Serial;

/**
 * 授信/用信人工审批专用命令。人工调整风险建议值必须走独立 override 复核入口。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CreditGrantCommandBo extends CreditAdminCommandBo {

    @Serial
    private static final long serialVersionUID = 1L;

    @Size(max = 500, message = "审批意见不能超过500字符")
    private String opinion;

    private BigDecimal approveAmount;

    private Integer approveTerm;

    private BigDecimal approveRate;

    @Size(max = 500, message = "调整原因不能超过500字符")
    private String adjustReason;
}
