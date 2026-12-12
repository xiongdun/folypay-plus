package org.dromara.credit.core;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 风控决策结果
 *
 * @author folypay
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

    public static RiskResult pass(Integer score) {
        return new RiskResult(score, "PASS");
    }

    public static RiskResult reject(Integer score) {
        return new RiskResult(score, "REJECT");
    }

}
