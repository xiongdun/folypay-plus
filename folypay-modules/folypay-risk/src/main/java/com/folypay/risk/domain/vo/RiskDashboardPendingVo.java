package com.folypay.risk.domain.vo;

import lombok.Data;

/**
 * 风险待办数量。
 */
@Data
public class RiskDashboardPendingVo {

    private long pendingCount;

    public static RiskDashboardPendingVo of(long pendingCount) {
        RiskDashboardPendingVo vo = new RiskDashboardPendingVo();
        vo.setPendingCount(pendingCount);
        return vo;
    }
}
