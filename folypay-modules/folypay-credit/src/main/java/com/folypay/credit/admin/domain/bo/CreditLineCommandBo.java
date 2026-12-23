package com.folypay.credit.admin.domain.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.io.Serial;

/**
 * 额度调整/冻结/解冻专用命令；expectedVersion 为详情读取的乐观锁版本。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CreditLineCommandBo extends CreditAdminCommandBo {

    @Serial
    private static final long serialVersionUID = 1L;

    private BigDecimal targetTotal;
}
