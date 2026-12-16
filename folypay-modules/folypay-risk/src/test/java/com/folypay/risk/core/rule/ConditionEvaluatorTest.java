package com.folypay.risk.core.rule;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.folypay.risk.core.rule.ConditionOperator.BETWEEN;
import static com.folypay.risk.core.rule.ConditionOperator.EQ;
import static com.folypay.risk.core.rule.ConditionOperator.GE;
import static com.folypay.risk.core.rule.ConditionOperator.GT;
import static com.folypay.risk.core.rule.ConditionOperator.IN;
import static com.folypay.risk.core.rule.ConditionOperator.IS_NOT_NULL;
import static com.folypay.risk.core.rule.ConditionOperator.IS_NULL;
import static com.folypay.risk.core.rule.ConditionOperator.LE;
import static com.folypay.risk.core.rule.ConditionOperator.LT;
import static com.folypay.risk.core.rule.ConditionOperator.NE;
import static com.folypay.risk.core.rule.ConditionOperator.NOT_IN;
import static com.folypay.risk.core.rule.LogicalOperator.ALL;
import static com.folypay.risk.core.rule.LogicalOperator.ANY;
import static com.folypay.risk.core.rule.LogicalOperator.NOT;
import static com.folypay.risk.core.rule.ValueType.BOOLEAN;
import static com.folypay.risk.core.rule.ValueType.DATETIME;
import static com.folypay.risk.core.rule.ValueType.DECIMAL;
import static com.folypay.risk.core.rule.ValueType.INTEGER;
import static com.folypay.risk.core.rule.ValueType.STRING;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("结构化条件树离线求值")
class ConditionEvaluatorTest {

    private final ConditionEvaluator evaluator = new ConditionEvaluator();

    @Test
    @DisplayName("ALL、ANY、NOT 支持嵌套组合")
    void shouldEvaluateNestedLogicalConditions() {
        ComparisonCondition adult = ComparisonCondition.of("age", INTEGER, GE, 18);
        ComparisonCondition supportedCountry = ComparisonCondition.set("country", STRING, IN, List.of("MX", "US"));
        LogicalCondition expression = LogicalCondition.of(ALL, adult,
            LogicalCondition.of(ANY, supportedCountry,
                ComparisonCondition.of("vip", BOOLEAN, EQ, true)),
            LogicalCondition.of(NOT, ComparisonCondition.of("blacklisted", BOOLEAN, EQ, true)));

        assertAll(
            () -> assertTrue(evaluator.evaluate(expression,
                Map.of("age", "20", "country", "MX", "vip", false, "blacklisted", false))),
            () -> assertFalse(evaluator.evaluate(expression,
                Map.of("age", 17, "country", "MX", "vip", false, "blacklisted", false))),
            () -> assertTrue(evaluator.evaluate(LogicalCondition.of(NOT,
                ComparisonCondition.of("blacklisted", BOOLEAN, EQ, true)), Map.of("blacklisted", false)))
        );
    }

    @Test
    @DisplayName("ALL 和 ANY 短路且不计算无意义分支")
    void shouldShortCircuitLogicalConditions() {
        ComparisonCondition invalidNumber = ComparisonCondition.of("amount", DECIMAL, GT, 1);
        Map<String, Object> context = Map.of("amount", "not-a-number");
        assertAll(
            () -> assertFalse(evaluator.evaluate(LogicalCondition.of(ALL,
                ComparisonCondition.of("amount", STRING, EQ, "different"), invalidNumber), context)),
            () -> assertTrue(evaluator.evaluate(LogicalCondition.of(ANY,
                ComparisonCondition.of("amount", STRING, EQ, "not-a-number"), invalidNumber), context))
        );
    }

    @Test
    @DisplayName("DECIMAL 覆盖全部比较、集合和闭区间操作符")
    void shouldEvaluateAllDecimalOperators() {
        Map<String, BigDecimal> context = Map.of("amount", new BigDecimal("100.00"));
        assertAll(
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("amount", DECIMAL, EQ, "100.000"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("amount", DECIMAL, NE, "100.001"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("amount", DECIMAL, GT, "99.999"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("amount", DECIMAL, GE, "100"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("amount", DECIMAL, LT, "100.001"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("amount", DECIMAL, LE, "100.000"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.set("amount", DECIMAL, IN,
                List.of("99", "100.000")), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.set("amount", DECIMAL, NOT_IN,
                List.of("101", "102")), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.between("amount", DECIMAL,
                "100.000", "100.00"), context)),
            () -> assertFalse(evaluator.evaluate(ComparisonCondition.of("amount", DECIMAL, GT, "100"), context))
        );
    }

    @Test
    @DisplayName("金额精度不经过 double，scale 不影响相等语义")
    void shouldPreserveDecimalPrecision() {
        BigDecimal precise = new BigDecimal("9007199254740993.000000000000000001");
        BigDecimal sum = new BigDecimal("0.1").add(new BigDecimal("0.2"));
        assertAll(
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("amount", DECIMAL, EQ,
                "9007199254740993.000000000000000001"), Map.of("amount", precise))),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("amount", DECIMAL, NE,
                "9007199254740993.000000000000000002"), Map.of("amount", precise))),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("sum", DECIMAL, EQ, "0.300"),
                Map.of("sum", sum))),
            () -> assertThrows(ConditionEvaluationException.class, () -> evaluator.evaluate(
                ComparisonCondition.of("amount", DECIMAL, EQ, 1), Map.of("amount", 0.1d)))
        );
    }

    @Test
    @DisplayName("INTEGER 严格转换且拒绝小数和溢出")
    void shouldEvaluateIntegerAndRejectLossyConversion() {
        Map<String, Object> context = Map.of("count", "42");
        assertAll(
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("count", INTEGER, EQ, 42L), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.set("count", INTEGER, IN,
                List.of("41", "42.0")), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.between("count", INTEGER, 42, 42), context)),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ComparisonCondition.of("count", INTEGER, EQ, "1.5")),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ComparisonCondition.of("count", INTEGER, EQ, "9223372036854775808")),
            () -> assertThrows(ConditionEvaluationException.class, () -> evaluator.evaluate(
                ComparisonCondition.of("count", INTEGER, EQ, 1), Map.of("count", 1.0d)))
        );
    }

    @Test
    @DisplayName("BOOLEAN 仅接受布尔值和 true/false 字符串")
    void shouldEvaluateBooleanSafely() {
        Map<String, Object> context = Map.of("enabled", "TrUe");
        assertAll(
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("enabled", BOOLEAN, EQ, true), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("enabled", BOOLEAN, NE, false), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.set("enabled", BOOLEAN, IN,
                List.of(true, false)), context)),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ComparisonCondition.of("enabled", BOOLEAN, EQ, "yes")),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ComparisonCondition.of("enabled", BOOLEAN, GT, false))
        );
    }

    @Test
    @DisplayName("DATETIME 支持决策时点及带时区时间的 UTC 比较")
    void shouldEvaluateDateTimeAtExplicitInstant() {
        Map<String, Object> context = Map.of("decisionTime", "2026-12-15T12:00:00+02:00");
        assertAll(
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("decisionTime", DATETIME, EQ,
                "2026-12-15T10:00:00Z"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("decisionTime", DATETIME, GT,
                LocalDateTime.of(2026, 12, 15, 9, 59)), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.between("decisionTime", DATETIME,
                Instant.parse("2026-12-15T09:00:00Z"), "2026-12-15T11:00:00Z"), context)),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ComparisonCondition.of("decisionTime", DATETIME, EQ, "2026-02-30T10:00:00"))
        );
    }

    @Test
    @DisplayName("STRING 使用大小写敏感的字典序比较")
    void shouldEvaluateStringOperators() {
        Map<String, Object> context = Map.of("code", "MX");
        assertAll(
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("code", STRING, EQ, "MX"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("code", STRING, NE, "mx"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("code", STRING, GT, "MA"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("code", STRING, GE, "MX"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("code", STRING, LT, "US"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("code", STRING, LE, "MX"), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.set("code", STRING, NOT_IN,
                List.of("CN", "US")), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.between("code", STRING, "MA", "MZ"), context))
        );
    }

    @Test
    @DisplayName("空值、缺失和真实零值保持不同语义")
    void shouldEvaluateNullAndZeroDistinctly() {
        Map<String, Object> context = new HashMap<>();
        context.put("nullable", null);
        context.put("count", BigDecimal.ZERO);
        assertAll(
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.nullCheck("missing", STRING, IS_NULL), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.nullCheck("nullable", STRING, IS_NULL), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.nullCheck("count", DECIMAL, IS_NOT_NULL), context)),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("count", DECIMAL, EQ, 0), context)),
            () -> assertFalse(evaluator.evaluate(ComparisonCondition.of("nullable", STRING, NE, "x"), context)),
            () -> assertFalse(evaluator.evaluate(ComparisonCondition.set("nullable", STRING, NOT_IN,
                List.of("x")), context))
        );
    }

    @Test
    @DisplayName("非法表达式和变量值给出明确异常")
    void shouldRejectInvalidExpressionsAndValues() {
        assertAll(
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ComparisonCondition.of(" ", DECIMAL, EQ, 1)),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ComparisonCondition.of("amount", DECIMAL, EQ, null)),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> new ComparisonCondition("amount", DECIMAL, EQ, List.of())),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> new ComparisonCondition("amount", DECIMAL, EQ, List.of(1, 2))),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ComparisonCondition.set("amount", DECIMAL, IN, List.of())),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ComparisonCondition.between("amount", DECIMAL, 2, 1)),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ComparisonCondition.of("amount", DECIMAL, EQ, "not-a-number")),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> LogicalCondition.of(NOT,
                    ComparisonCondition.of("a", STRING, EQ, "a"),
                    ComparisonCondition.of("b", STRING, EQ, "b"))),
            () -> assertThrows(ConditionEvaluationException.class,
                () -> ConditionOperator.from("SCRIPT")),
            () -> assertThrows(ConditionEvaluationException.class, () -> ValueType.from("OBJECT")),
            () -> assertThrows(ConditionEvaluationException.class, () -> LogicalOperator.from("XOR"))
        );
    }

    @Test
    @DisplayName("SQL、SpEL 和脚本片段只作为普通字符串字面量")
    void shouldTreatExecutableLookingTextAsLiteral() {
        String spel = "T(java.lang.Runtime).getRuntime().exec('calc')";
        String sql = "1 = 1; DROP TABLE risk_decision";
        assertAll(
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("text", STRING, EQ, spel),
                Map.of("text", spel))),
            () -> assertTrue(evaluator.evaluate(ComparisonCondition.of("text", STRING, EQ, sql),
                Map.of("text", sql)))
        );
    }

    @Test
    @DisplayName("条件树的子条件和操作数集合不可变")
    void shouldKeepConditionTreeImmutable() {
        List<Condition> children = new ArrayList<>();
        children.add(ComparisonCondition.of("a", STRING, EQ, "a"));
        LogicalCondition logical = new LogicalCondition(ALL, children);
        children.clear();

        List<Object> operands = new ArrayList<>();
        operands.add("100.0");
        ComparisonCondition comparison = new ComparisonCondition("amount", DECIMAL, IN, operands);
        operands.add("200");

        assertAll(
            () -> assertEquals(1, logical.children().size()),
            () -> assertThrows(UnsupportedOperationException.class, () -> logical.children().clear()),
            () -> assertEquals(1, comparison.operands().size()),
            () -> assertThrows(UnsupportedOperationException.class, () -> comparison.operands().clear())
        );
    }
}
