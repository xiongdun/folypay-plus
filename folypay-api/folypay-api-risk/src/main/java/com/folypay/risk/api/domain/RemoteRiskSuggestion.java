package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险定价与额度建议。最终批准值由 credit 按产品约束确定并单独留痕。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
public class RemoteRiskSuggestion implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 建议额度 */
    private BigDecimal amount;

    /** 币种 */
    private String currency;

    /** 建议期限(期数) */
    private Integer term;

    /** 建议年利率(小数) */
    private BigDecimal rate;

    /** 建议 CAT 总年化成本(小数) */
    private BigDecimal catRate;

    /** 建议首付比例(小数) */
    private BigDecimal downPaymentRate;

    /** 建议首付金额 */
    private BigDecimal downPaymentAmount;

    /** 建议最早放款时间 */
    private LocalDateTime earliestDisburseTime;

    /** 建议风险等级 */
    private String riskGrade;
}
