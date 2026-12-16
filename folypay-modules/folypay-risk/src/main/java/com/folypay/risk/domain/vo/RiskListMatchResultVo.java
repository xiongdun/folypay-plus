package com.folypay.risk.domain.vo;

import java.util.List;

/**
 * 名单命中结果，显式区分正常查询与不可用降级。
 *
 * @param available 名单是否可用
 * @param degraded 是否发生降级
 * @param degradeCode 降级编码
 * @param degradeReason 降级原因
 * @param entries 决策时点有效记录
 */
public record RiskListMatchResultVo(
    boolean available,
    boolean degraded,
    String degradeCode,
    String degradeReason,
    List<RiskListEntryVo> entries
) {

    public RiskListMatchResultVo {
        entries = entries == null ? List.of() : List.copyOf(entries);
    }

    public static RiskListMatchResultVo available(List<RiskListEntryVo> entries) {
        return new RiskListMatchResultVo(true, false, "", "", entries);
    }

    public static RiskListMatchResultVo degraded(String reason) {
        return new RiskListMatchResultVo(false, true, "RISK_LIST_UNAVAILABLE", reason, List.of());
    }
}
