package com.folypay.credit.domain.bo;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 额度调整风险决策业务对象。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
public class CreditLimitAdjustBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 幂等请求号，同时作为 LIMIT_ADJUST 风险决策请求流水号。 */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 128, message = "requestId 不能超过128字符")
    private String requestId;

    /** 额度账户ID，与授信合同ID至少提供一个。 */
    private Long lineId;

    /** 授信合同ID，与额度账户ID至少提供一个。 */
    private Long creditContractId;

    /** 客户ID，提供时校验与额度账户归属一致。 */
    private Long customerId;

    /** 目标总额度。 */
    @NotNull(message = "目标额度不能为空")
    @DecimalMin(value = "0", message = "目标额度不能小于零")
    private BigDecimal targetAmount;

    /** 调整原因。 */
    @NotBlank(message = "调整原因不能为空")
    @Size(max = 500, message = "调整原因不能超过500字符")
    private String reason;

    /** 触发来源，例如 MANUAL/POSTLOAN/AUTO。 */
    @Size(max = 64, message = "触发来源不能超过64字符")
    private String source;
}
