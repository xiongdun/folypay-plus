package com.folypay.credit.admin.domain.vo;

import lombok.Data;

/**
 * 信贷待办数量。
 */
@Data
public class CreditDashboardPendingVo {

    private long pendingCount;

    public static CreditDashboardPendingVo of(long pendingCount) {
        CreditDashboardPendingVo vo = new CreditDashboardPendingVo();
        vo.setPendingCount(pendingCount);
        return vo;
    }
}
