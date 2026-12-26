package com.folypay.risk.core.variable;

import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.enums.VariableSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("受控派生函数树与边界校验")
class DerivedFunctionTreeTest {

    private static final Instant DECISION_TIME = Instant.parse("2026-12-26T12:00:00Z");
    private final VariableResolutionEngine engine = new VariableResolutionEngine(List.of(
        new ContextVariableResolver(), new DerivedVariableResolver()));

    @Test
    @DisplayName("日期差、格式化、正则、集合、条件分支与去重计数按函数白名单计算")
    void shouldEvaluateDateStringSetBranchAndDistinctFunctions() {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("lastApplyDate", "2026-12-01T08:00:00");
        snapshot.put("deviceIds", List.of("D1", "D2", "D1", "D3"));
        snapshot.put("phone", "13800138000");
        VariableResolutionContext context = new VariableResolutionContext(DECISION_TIME, "2001", "OFF-V1",
            snapshotMap(snapshot));

        Object days = evaluate(context, "days", "NUMBER", List.of("lastApplyDate"),
            map("function", "DATEDIFF", "arguments", List.of(text("2026-12-26T08:00:00"),
                map("reference", "lastApplyDate"))));
        Object formatted = evaluate(context, "formatted", "STRING", List.of("lastApplyDate"),
            map("function", "DATE_FORMAT", "arguments", List.of(map("reference", "lastApplyDate"),
                text("yyyyMMdd"))));
        Object mobile = evaluate(context, "mobile", "NUMBER", List.of("phone"),
            map("function", "REGEX_MATCH", "arguments", List.of(map("reference", "phone"), text("^1[3-9]\\d{9}$"))));
        Object distinct = evaluate(context, "distinctDevices", "NUMBER", List.of("deviceIds"),
            map("function", "SET_DISTINCT_COUNT", "arguments", List.of(map("reference", "deviceIds"))));
        Object contains = evaluate(context, "hasDevice", "NUMBER", List.of("deviceIds"),
            map("function", "SET_CONTAINS", "arguments", List.of(map("reference", "deviceIds"), text("D2"))));
        Object branch = evaluate(context, "branch", "NUMBER", List.of("phone"),
            map("function", "IF", "arguments", List.of(
                map("function", "REGEX_MATCH", "arguments", List.of(map("reference", "phone"), text("^138"))),
                map("constant", 10), map("constant", 20))));

        assertAll(
            () -> assertEquals(0, new BigDecimal("25").compareTo(decimal(days))),
            () -> assertEquals("20261201", formatted),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(decimal(mobile))),
            () -> assertEquals(0, new BigDecimal("3").compareTo(decimal(distinct))),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(decimal(contains))),
            () -> assertEquals(0, new BigDecimal("10").compareTo(decimal(branch)))
        );
    }

    @Test
    @DisplayName("窗口统计、比率精度、时间衰减、空值默认与盖帽按批准规则计算")
    void shouldEvaluateWindowRatioDecayDefaultAndCap() {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("dailyAmounts", List.of(100, 200, 300));
        snapshot.put("income", 1000);
        snapshot.put("debt", 300);
        snapshot.put("oldEventTime", "2026-12-16T12:00:00");
        snapshot.put("optionalPhone", null);
        VariableResolutionContext context = new VariableResolutionContext(DECISION_TIME, "2001", "OFF-V1",
            snapshotMap(snapshot));

        Object avg = evaluate(context, "avg", "NUMBER", List.of("dailyAmounts"),
            map("function", "WINDOW_AVG", "arguments", List.of(map("reference", "dailyAmounts"))));
        Object ratio = evaluate(context, "dti", "NUMBER", List.of("income", "debt"),
            map("function", "RATIO", "arguments", List.of(map("reference", "debt"), map("reference", "income")),
                "options", Map.of("scale", 4)));
        Object decay = evaluate(context, "decay", "NUMBER", List.of("oldEventTime"),
            map("function", "TIME_DECAY", "arguments", List.of(map("reference", "oldEventTime"),
                text("2026-12-26T12:00:00"), map("constant", 10))));
        Object fallback = evaluate(context, "fallback", "STRING", List.of("optionalPhone"),
            map("function", "COALESCE", "arguments", List.of(map("reference", "optionalPhone"), text("UNKNOWN"))));
        Object capped = evaluate(context, "capped", "NUMBER", List.of("income"),
            map("function", "CAP", "arguments", List.of(map("reference", "income"), map("constant", 0),
                map("constant", 800))));

        assertAll(
            () -> assertEquals(0, new BigDecimal("200").compareTo(decimal(avg))),
            () -> assertEquals(0, new BigDecimal("0.3000").compareTo(decimal(ratio))),
            () -> assertTrue(decimal(decay).compareTo(new BigDecimal("0.5")) >= 0
                && decimal(decay).compareTo(new BigDecimal("0.51")) <= 0),
            () -> assertEquals("UNKNOWN", fallback),
            () -> assertEquals(0, new BigDecimal("800").compareTo(decimal(capped)))
        );
    }

    @Test
    @DisplayName("缺失输入不被当作真实零值，默认值函数可显式兜底")
    void shouldDistinguishMissingFromZero() {
        VariableResolutionContext context = new VariableResolutionContext(DECISION_TIME, "2001", "OFF-V1", Map.of());
        VariableDefinition plain = new VariableDefinition("missingIncome", "NUMBER", VariableSource.DERIVED,
            "DERIVED", "V1", List.of("absentIncome"), DerivedExpressionParser.parse(
                map("reference", "absentIncome")), null);
        VariableDefinition withDefault = new VariableDefinition("defaultIncome", "NUMBER", VariableSource.DERIVED,
            "DERIVED", "V1", List.of("absentIncome"), DerivedExpressionParser.parse(
                map("function", "COALESCE", "arguments", List.of(map("reference", "absentIncome"),
                    map("constant", 0)))), null);

        VariableDefinition absent = VariableDefinition.basic("absentIncome", "NUMBER", VariableSource.CONTEXT,
            "request", "v1");
        VariableResolutionResult result = engine.resolve(List.of(absent, plain, withDefault), context);

        assertTrue(result.values().get("missingIncome").missing());
        assertEquals(MissingReason.NOT_COLLECTED, result.values().get("missingIncome").missingReason());
        assertEquals(0, BigDecimal.ZERO.compareTo(decimal(result.values().get("defaultIncome").value())));
    }

    @Test
    @DisplayName("非法函数、非法运算符、类型不匹配和除零被明确拒绝并指出位置")
    void shouldRejectIllegalFunctionTypeMismatchAndDivisionByZero() {
        VariableResolutionException illegalFunction = assertThrows(VariableResolutionException.class,
            () -> DerivedExpressionParser.parse(map("function", "EVAL_SCRIPT",
                "arguments", List.of(map("reference", "x")))));
        assertTrue(illegalFunction.getMessage().contains("EVAL_SCRIPT"));
        assertTrue(illegalFunction.getMessage().contains("$.arguments") || illegalFunction.getMessage().contains("$"));
        assertThrows(VariableResolutionException.class,
            () -> DerivedExpressionParser.parse(map("operator", "MODULO", "left", map("constant", 1),
                "right", map("constant", 2))));

        Map<String, Object> snapshot = Map.of("income", "not-a-number", "zero", 0);
        VariableResolutionContext context = new VariableResolutionContext(DECISION_TIME, "2001", "OFF-V1",
            snapshotMap(snapshot));
        VariableDefinition ratio = new VariableDefinition("ratio", "NUMBER", VariableSource.DERIVED,
            "DERIVED", "V1", List.of("income", "zero"), DerivedExpressionParser.parse(
                map("function", "RATIO", "arguments", List.of(map("reference", "income"), map("reference", "zero")))),
            null);
        assertThrows(VariableResolutionException.class, () -> engine.resolve(List.of(ratio), context));

        VariableDefinition wrongType = new VariableDefinition("textResult", "NUMBER", VariableSource.DERIVED,
            "DERIVED", "V1", List.of("income"), DerivedExpressionParser.parse(
                map("function", "STRING_CONCAT", "arguments", List.of(map("reference", "income"), text("x")))),
            null);
        assertThrows(VariableResolutionException.class, () -> engine.resolve(List.of(wrongType), context));
        assertEquals(1, DerivedExpression.ALLOWED_FUNCTIONS.stream().filter(name -> "REGEX_MATCH".equals(name)).count());
        assertEquals("FUNC-1", DerivedExpression.ENGINE_VERSION);
    }

    private Object evaluate(VariableResolutionContext context, String code, String dataType, List<String> deps,
                            Map<String, Object> expression) {
        VariableDefinition definition = new VariableDefinition(code, dataType, VariableSource.DERIVED,
            "DERIVED", "V1", deps, DerivedExpressionParser.parse(expression), null);
        List<VariableDefinition> definitions = new java.util.ArrayList<>();
        for (String dep : deps) {
            if (!dep.equals(code)) {
                VariableSnapshot snapshot = context.contextValues().get(dep);
                String depType = snapshot == null || snapshot.value() == null ? "STRING"
                    : snapshot.value() instanceof Number ? "NUMBER"
                    : snapshot.value() instanceof Boolean ? "BOOLEAN"
                    : snapshot.value() instanceof List<?> || snapshot.value() instanceof Map<?, ?> ? "JSON" : "STRING";
                definitions.add(VariableDefinition.basic(dep, depType, VariableSource.CONTEXT, "request", "v1"));
            }
        }
        definitions.add(definition);
        return engine.resolve(definitions, context).values().get(code).value();
    }

    private Map<String, VariableSnapshot> snapshotMap(Map<String, Object> values) {
        Map<String, VariableSnapshot> snapshots = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            LocalDateTime event = LocalDateTime.of(2026, 12, 1, 8, 0);
            Instant instant = event.toInstant(ZoneOffset.UTC);
            snapshots.put(entry.getKey(), entry.getValue() == null
                ? VariableSnapshot.missing(MissingReason.NOT_COLLECTED)
                : VariableSnapshot.present(entry.getValue(), instant, instant));
        }
        return snapshots;
    }

    private BigDecimal decimal(Object value) {
        return (BigDecimal) value;
    }

    private static Map<String, Object> map(Object... pairs) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            result.put(pairs[index].toString(), pairs[index + 1]);
        }
        return result;
    }

    private static Map<String, Object> text(String value) {
        return map("text", value);
    }
}
