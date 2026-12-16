package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 可重复的风险评分、等级、原因码、额度和定价纯计算。
 */
@Component
public class RiskAssessmentCalculator {

    private static final BigDecimal MAX_SCORE = new BigDecimal("1000");
    private static final BigDecimal REJECT_SCORE = new BigDecimal("400");
    private static final BigDecimal PASS_SCORE = new BigDecimal("650");
    private static final BigDecimal LOW_SCORE = new BigDecimal("750");
    private static final BigDecimal MEDIUM_SCORE = new BigDecimal("600");
    private static final BigDecimal FRAUD_REJECT_SCORE = new BigDecimal("600");

    /**
     * 按固定输入计算风险建议，不读取或修改 credit 业务数据。
     *
     * @param variables 已冻结的策略输入变量
     * @return 不可变风险建议
     */
    public RiskAssessment calculate(Map<String, Object> variables) {
        BigDecimal baseScore = requiredDecimal(variables, "baseScore");
        BigDecimal fraudScore = optionalDecimal(variables, "fraudScore", BigDecimal.ZERO);
        BigDecimal fraudWeight = optionalDecimal(variables, "fraudPenaltyWeight", new BigDecimal("0.20"));
        validateRange(baseScore, BigDecimal.ZERO, MAX_SCORE, "baseScore");
        validateRange(fraudScore, BigDecimal.ZERO, MAX_SCORE, "fraudScore");
        validateRange(fraudWeight, BigDecimal.ZERO, BigDecimal.ONE, "fraudPenaltyWeight");

        BigDecimal riskScore = baseScore.subtract(fraudScore.multiply(fraudWeight))
            .max(BigDecimal.ZERO).setScale(4, RoundingMode.HALF_UP);
        fraudScore = fraudScore.setScale(4, RoundingMode.HALF_UP);
        String riskGrade = riskGrade(riskScore);
        DecisionOutcome outcome = outcome(variables, riskScore, fraudScore);
        List<String> reasonCodes = reasonCodes(outcome, riskScore, fraudScore);

        BigDecimal suggestAmount = null;
        BigDecimal suggestRate = null;
        if (outcome == DecisionOutcome.PASS) {
            BigDecimal requestedAmount = optionalDecimal(variables, "applyAmount", BigDecimal.ZERO);
            BigDecimal riskAmountLimit = optionalDecimal(variables, "riskAmountLimit", requestedAmount);
            if (requestedAmount.signum() < 0 || riskAmountLimit.signum() < 0) {
                throw new ServiceException("建议额度输入不能为负数");
            }
            BigDecimal baseRate = optionalDecimal(variables, "baseRate", BigDecimal.ZERO);
            BigDecimal riskPremium = optionalDecimal(variables, "riskPremium", BigDecimal.ZERO);
            if (baseRate.signum() < 0 || riskPremium.signum() < 0) {
                throw new ServiceException("定价输入不能为负数");
            }
            suggestAmount = requestedAmount.min(riskAmountLimit).setScale(2, RoundingMode.HALF_UP);
            suggestRate = baseRate.add(riskPremium).setScale(6, RoundingMode.HALF_UP);
        }
        return new RiskAssessment(outcome, riskScore, fraudScore, riskGrade,
            suggestAmount, suggestRate, reasonCodes);
    }

    private DecisionOutcome outcome(Map<String, Object> variables, BigDecimal riskScore, BigDecimal fraudScore) {
        if (!booleanValue(variables, "requiredDataAvailable", true)) {
            return DecisionOutcome.WAITING_DATA;
        }
        if (booleanValue(variables, "supplementRequired", false)) {
            return DecisionOutcome.SUPPLEMENT;
        }
        if (riskScore.compareTo(REJECT_SCORE) < 0 || fraudScore.compareTo(FRAUD_REJECT_SCORE) >= 0) {
            return DecisionOutcome.REJECT;
        }
        if (riskScore.compareTo(PASS_SCORE) < 0) {
            return DecisionOutcome.MANUAL;
        }
        return DecisionOutcome.PASS;
    }

    private List<String> reasonCodes(DecisionOutcome outcome, BigDecimal riskScore, BigDecimal fraudScore) {
        List<String> reasonCodes = new ArrayList<>();
        switch (outcome) {
            case WAITING_DATA -> reasonCodes.add("REQUIRED_DATA_PENDING");
            case SUPPLEMENT -> reasonCodes.add("SUPPLEMENT_REQUIRED");
            case REJECT -> {
                if (fraudScore.compareTo(FRAUD_REJECT_SCORE) >= 0) {
                    reasonCodes.add("FRAUD_RISK_HIGH");
                }
                if (riskScore.compareTo(REJECT_SCORE) < 0) {
                    reasonCodes.add("SCORE_BELOW_CUTOFF");
                }
            }
            case MANUAL -> reasonCodes.add("SCORE_REVIEW_REQUIRED");
            case PASS -> reasonCodes.add("POLICY_PASS");
            case FAIL -> throw new IllegalArgumentException("技术失败不是策略计算结果");
        }
        return List.copyOf(reasonCodes);
    }

    private String riskGrade(BigDecimal riskScore) {
        if (riskScore.compareTo(LOW_SCORE) >= 0) {
            return "LOW";
        }
        if (riskScore.compareTo(MEDIUM_SCORE) >= 0) {
            return "MEDIUM";
        }
        if (riskScore.compareTo(REJECT_SCORE) >= 0) {
            return "HIGH";
        }
        return "CRITICAL";
    }

    private BigDecimal requiredDecimal(Map<String, Object> variables, String key) {
        Object value = variables.get(key);
        if (value == null) {
            throw new ServiceException("缺少必要决策变量: " + key);
        }
        return decimal(value, key);
    }

    private BigDecimal optionalDecimal(Map<String, Object> variables, String key, BigDecimal defaultValue) {
        Object value = variables.get(key);
        return value == null ? defaultValue : decimal(value, key);
    }

    private BigDecimal decimal(Object value, String key) {
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException exception) {
            throw new ServiceException("决策变量必须为数值: " + key);
        }
    }

    private boolean booleanValue(Map<String, Object> variables, String key, boolean defaultValue) {
        Object value = variables.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean booleanValue) {
            return booleanValue;
        }
        if ("true".equalsIgnoreCase(value.toString()) || "false".equalsIgnoreCase(value.toString())) {
            return Boolean.parseBoolean(value.toString());
        }
        throw new ServiceException("决策变量必须为布尔值: " + key);
    }

    private void validateRange(BigDecimal value, BigDecimal minimum, BigDecimal maximum, String key) {
        if (value.compareTo(minimum) < 0 || value.compareTo(maximum) > 0) {
            throw new ServiceException("决策变量超出允许范围: " + key);
        }
    }
}
