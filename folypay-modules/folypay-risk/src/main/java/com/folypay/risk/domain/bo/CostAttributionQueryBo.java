package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 外部数据成本与 ROI 查询条件。 */
@Data
public class CostAttributionQueryBo implements Serializable {
    private LocalDateTime fromTime;
    private LocalDateTime toTime;
    private Long productId;
    private String channelCode;
    private LocalDateTime asOfTime;
}
