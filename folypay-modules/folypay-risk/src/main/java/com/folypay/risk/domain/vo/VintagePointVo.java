package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** Vintage 成熟表现点。 */
@Data
public class VintagePointVo implements Serializable {
    private String cohortMonth;
    private Integer mob;
    private long maturedSamples;
    private long badSamples;
    private BigDecimal badRate = BigDecimal.ZERO;
}
