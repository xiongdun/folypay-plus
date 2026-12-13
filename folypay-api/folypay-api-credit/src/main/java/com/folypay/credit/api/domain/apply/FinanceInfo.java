package com.folypay.credit.api.domain.apply;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 进件收入与负债信息
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class FinanceInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 类型(INCOME收入 OBLIGATION负债)
     */
    @NotBlank(message = "收支类型不能为空")
    private String financeType;

    /**
     * 类别(NOMINA REMESA RENTA NEGOCIO PENSION HIPOTECA AUTO TARJETA等)
     */
    private String category;

    /**
     * 收入金额或月供
     */
    @NotNull(message = "金额不能为空")
    private BigDecimal amount;

    /**
     * 频率(仅收入)
     */
    private String frequency;

    /**
     * 机构(仅负债)
     */
    private String institution;

    /**
     * 余额(仅负债)
     */
    private BigDecimal balance;

    /**
     * 剩余期数(仅负债)
     */
    private Integer remainingTerm;

    /**
     * 证明类型
     */
    private String proofType;

}
