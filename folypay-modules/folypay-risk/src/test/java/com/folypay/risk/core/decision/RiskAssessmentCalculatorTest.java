package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 风险评分与建议的纯计算及 credit 副作用边界测试。
 */
@DisplayName("风险评分与额度定价纯计算")
class RiskAssessmentCalculatorTest {

    private final RiskAssessmentCalculator calculator = new RiskAssessmentCalculator();

    @Test
    @DisplayName("通过结果输出评分等级原因码及受风险上限约束的建议")
    void shouldCalculatePassAdviceWithoutChangingInput() {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("baseScore", new BigDecimal("800"));
        variables.put("fraudScore", new BigDecimal("100"));
        variables.put("applyAmount", new BigDecimal("12000"));
        variables.put("riskAmountLimit", new BigDecimal("10000"));
        variables.put("baseRate", new BigDecimal("0.12"));
        variables.put("riskPremium", new BigDecimal("0.015"));
        Map<String, Object> original = new LinkedHashMap<>(variables);

        RiskAssessment assessment = calculator.calculate(variables);

        assertAll(
            () -> assertEquals(new BigDecimal("780.0000"), assessment.riskScore()),
            () -> assertEquals(new BigDecimal("100.0000"), assessment.fraudScore()),
            () -> assertEquals("LOW", assessment.riskGrade()),
            () -> assertEquals(DecisionOutcome.PASS, assessment.outcome()),
            () -> assertEquals(java.util.List.of("POLICY_PASS"), assessment.reasonCodes()),
            () -> assertEquals(new BigDecimal("10000.00"), assessment.suggestAmount()),
            () -> assertEquals(new BigDecimal("0.135000"), assessment.suggestRate()),
            () -> assertEquals(original, variables)
        );
    }

    @Test
    @DisplayName("拒绝和人工仅返回风险建议结果，不生成通过额度")
    void shouldCalculateRejectAndManualRoutes() {
        RiskAssessment rejected = calculator.calculate(Map.of(
            "baseScore", new BigDecimal("500"), "fraudScore", new BigDecimal("700")));
        RiskAssessment manual = calculator.calculate(Map.of("baseScore", new BigDecimal("600")));

        assertAll(
            () -> assertEquals(DecisionOutcome.REJECT, rejected.outcome()),
            () -> assertEquals("CRITICAL", rejected.riskGrade()),
            () -> assertTrue(rejected.reasonCodes().contains("FRAUD_RISK_HIGH")),
            () -> assertTrue(rejected.reasonCodes().contains("SCORE_BELOW_CUTOFF")),
            () -> assertNull(rejected.suggestAmount()),
            () -> assertEquals(DecisionOutcome.MANUAL, manual.outcome()),
            () -> assertEquals("MEDIUM", manual.riskGrade()),
            () -> assertEquals(java.util.List.of("SCORE_REVIEW_REQUIRED"), manual.reasonCodes()),
            () -> assertNull(manual.suggestAmount())
        );
    }

    @Test
    @DisplayName("等待数据与补件不是技术失败或业务拒绝")
    void shouldCalculateNonFinalWaitingRoutes() {
        assertEquals(DecisionOutcome.WAITING_DATA, calculator.calculate(Map.of(
            "baseScore", 800, "requiredDataAvailable", false)).outcome());
        assertEquals(DecisionOutcome.SUPPLEMENT, calculator.calculate(Map.of(
            "baseScore", 800, "supplementRequired", true)).outcome());
    }

    @Test
    @DisplayName("非法评分输入显式报错且不产生默认通过")
    void shouldRejectInvalidScoreInput() {
        assertThrows(ServiceException.class, () -> calculator.calculate(Map.of()));
        assertThrows(ServiceException.class, () -> calculator.calculate(Map.of("baseScore", -1)));
        assertThrows(ServiceException.class, () -> calculator.calculate(Map.of("baseScore", "not-a-number")));
    }

    @Test
    @DisplayName("纯计算类字节码不包含 credit 依赖或直接信贷副作用")
    void shouldHaveNoCreditDependency() throws IOException {
        String resource = RiskAssessmentCalculator.class.getName().replace('.', '/') + ".class";
        try (InputStream input = RiskAssessmentCalculator.class.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            String bytecode = new String(input.readAllBytes(), StandardCharsets.ISO_8859_1);
            assertAll(
                () -> assertFalse(bytecode.contains("com/folypay/credit")),
                () -> assertFalse(bytecode.contains("RemoteCredit")),
                () -> assertFalse(bytecode.contains("CreditLine")),
                () -> assertFalse(bytecode.contains("Contract"))
            );
        }
    }
}
