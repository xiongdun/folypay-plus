package org.dromara.credit.core;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 风控决策结果
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RiskResult {

    /**
     * 风控评分
     */
    private Integer score;

    /**
     * 决策结果(PASS通过 REJECT拒绝 REVIEW人工复核)
     */
    private String result;

    /**
     * pass
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static RiskResult pass(Integer score) {
        return new RiskResult(score, "PASS");
    }

    /**
     * reject
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public static RiskResult reject(Integer score) {
        return new RiskResult(score, "REJECT");
    }

}
