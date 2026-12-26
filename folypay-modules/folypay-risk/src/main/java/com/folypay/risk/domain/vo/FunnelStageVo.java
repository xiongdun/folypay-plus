package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 漏斗阶段统计。 */
@Data
public class FunnelStageVo implements Serializable {
    private String stage;
    private long count;
    private BigDecimal rate = BigDecimal.ZERO;
}
