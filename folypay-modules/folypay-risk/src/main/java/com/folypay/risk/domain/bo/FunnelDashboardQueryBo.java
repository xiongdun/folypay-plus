package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 风控业务漏斗看板查询条件。 */
@Data
public class FunnelDashboardQueryBo implements Serializable {
    private LocalDateTime fromTime;
    private LocalDateTime toTime;
    private Long productId;
    private String channel;
    private String storeCode;
    private String customerGroup;
    private String strategyVersion;
    /** DAY/WEEK/MONTH */
    private String granularity = "DAY";
}
