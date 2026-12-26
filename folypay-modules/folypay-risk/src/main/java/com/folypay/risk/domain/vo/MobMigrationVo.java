package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** MOB 迁徙率结果。 */
@Data
public class MobMigrationVo implements Serializable {
    private Integer mob;
    private long maturedSamples;
    private long overdueSamples;
    private BigDecimal overdueRate = BigDecimal.ZERO;
    private BigDecimal migrationRate = BigDecimal.ZERO;
}
