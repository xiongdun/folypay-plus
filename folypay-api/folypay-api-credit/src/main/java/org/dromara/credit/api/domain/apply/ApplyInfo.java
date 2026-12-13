package org.dromara.credit.api.domain.apply;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 进件申请要素
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class ApplyInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 产品ID
     */
    @NotNull(message = "产品ID不能为空")
    private Long productId;

    /**
     * 申请额度
     */
    @NotNull(message = "申请额度不能为空")
    private BigDecimal applyAmount;

    /**
     * 币种(默认MXN)
     */
    private String currency;

    /**
     * 申请期限(期数)
     */
    private Integer applyTerm;

    /**
     * 贷款用途
     */
    private String purpose;

}
