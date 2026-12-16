package com.folypay.risk.core.model;

import com.folypay.common.encrypt.utils.EncryptUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("配置化评分卡执行器")
class ScorecardModelExecutorTest {

    private final ScorecardModelExecutor executor = new ScorecardModelExecutor();
    private final String artifact = defaultArtifact();

    @Test
    @DisplayName("固定样本返回精确分数、等级、原因、贡献及固定版本")
    void shouldExecuteFixedSample() {
        ModelMetadata metadata = metadata(artifact, true);
        ModelExecutionResult result = executor.execute(new ModelExecutionRequest(metadata, artifact, inputs("30")));

        assertAll(
            () -> assertEquals("SCORECARD", executor.supportedModelType()),
            () -> assertEquals("application-score", result.metadata().modelCode()),
            () -> assertEquals("v1.0.0", result.metadata().modelVersion()),
            () -> assertEquals("application-variables", result.metadata().variableSetCode()),
            () -> assertEquals("v3", result.metadata().variableSetVersion()),
            () -> assertEquals(metadata.artifactHash(), result.metadata().artifactHash()),
            () -> assertDecimal("530.85", result.score()),
            () -> assertEquals(2, result.score().scale()),
            () -> assertEquals("MEDIUM", result.grade()),
            () -> assertEquals(List.of("AGE_PRIME", "DEBT_LOW", "REGION_MX"), result.reasonCodes()),
            () -> assertEquals(List.of("age", "debt", "region"), result.contributions().stream()
                .map(ModelContribution::variableCode).toList()),
            () -> assertDecimal("30.1665", result.contributions().get(0).contribution()),
            () -> assertDecimal("-5.0", result.contributions().get(1).contribution()),
            () -> assertDecimal("5.555", result.contributions().get(2).contribution()),
            () -> assertFalse(result.contributions().get(1).missing())
        );
    }

    @Test
    @DisplayName("数值区间下界包含上界不包含，枚举分箱精确匹配")
    void shouldHonorIntervalBoundaries() {
        ModelExecutionResult atLower = executor.execute(request(artifact, inputs("25")));
        ModelExecutionResult belowLower = executor.execute(request(artifact, inputs("24.999")));
        ModelExecutionResult atUpper = executor.execute(request(artifact, inputs("40")));

        assertAll(
            () -> assertEquals("PRIME", atLower.contributions().get(0).binCode()),
            () -> assertEquals("YOUNG", belowLower.contributions().get(0).binCode()),
            () -> assertEquals("SENIOR", atUpper.contributions().get(0).binCode()),
            () -> assertEquals("REGION_MX", atLower.reasonCodes().get(2))
        );
    }

    @Test
    @DisplayName("真实零值正常分箱，缺失仅走显式 USE_SCORE 路径")
    void shouldDistinguishRealZeroFromMissing() {
        Map<String, Object> zeroInput = inputs("30");
        zeroInput.put("debt", BigDecimal.ZERO);
        Map<String, Object> missingInput = inputs("30");
        missingInput.put("debt", null);

        ModelExecutionResult zero = executor.execute(request(artifact, zeroInput));
        ModelExecutionResult missing = executor.execute(request(artifact, missingInput));

        assertAll(
            () -> assertFalse(zero.contributions().get(1).missing()),
            () -> assertEquals("LOW", zero.contributions().get(1).binCode()),
            () -> assertTrue(missing.contributions().get(1).missing()),
            () -> assertEquals("MISSING", missing.contributions().get(1).binCode()),
            () -> assertTrue(missing.reasonCodes().contains("DEBT_MISSING")),
            () -> assertFalse(missing.reasonCodes().contains("DEBT_LOW")),
            () -> assertDecimal("525.85", missing.score()),
            () -> assertNotEquals(zero.score(), missing.score())
        );
    }

    @Test
    @DisplayName("USE_DEFAULT 使用批准默认值且贡献明确标记缺失")
    void shouldUseConfiguredMissingDefault() {
        Map<String, Object> input = inputs("30");
        input.remove("age");

        ModelExecutionResult result = executor.execute(request(artifact, input));

        assertAll(
            () -> assertDecimal("530.85", result.score()),
            () -> assertTrue(result.contributions().get(0).missing()),
            () -> assertEquals("PRIME", result.contributions().get(0).binCode()),
            () -> assertEquals("AGE_MISSING", result.contributions().get(0).reasonCode()),
            () -> assertTrue(result.reasonCodes().contains("AGE_MISSING")),
            () -> assertTrue(result.reasonCodes().contains("AGE_PRIME"))
        );
    }

    @Test
    @DisplayName("FAIL 缺失策略不会隐式补零或返回分数")
    void shouldFailWhenMissingPolicyIsFail() {
        Map<String, Object> input = inputs("30");
        input.remove("region");

        ModelExecutionException exception = assertThrows(ModelExecutionException.class,
            () -> executor.execute(request(artifact, input)));

        assertTrue(exception.getMessage().contains("region"));
        assertTrue(exception.getMessage().contains("FAIL"));
    }

    @Test
    @DisplayName("重叠分箱、非法舍入和不完整缺失配置均被拒绝")
    void shouldRejectInvalidConfiguration() {
        String overlapping = artifact.replace("\"upper\": \"25\"", "\"upper\": \"26\"");
        String invalidRounding = artifact.replace("\"roundingMode\": \"HALF_UP\"",
            "\"roundingMode\": \"NOT_A_MODE\"");
        String incompleteMissing = artifact.replace(
            "\"action\": \"USE_SCORE\", \"score\": \"-20\"", "\"action\": \"USE_SCORE\"");

        assertAll(
            () -> assertTrue(assertThrows(ModelConfigurationException.class,
                () -> executor.execute(request(overlapping, inputs("30")))).getMessage().contains("重叠")),
            () -> assertTrue(assertThrows(ModelConfigurationException.class,
                () -> executor.execute(request(invalidRounding, inputs("30")))).getMessage().contains("roundingMode")),
            () -> assertTrue(assertThrows(ModelConfigurationException.class,
                () -> executor.execute(request(incompleteMissing, inputs("30")))).getMessage().contains("缺失得分"))
        );
    }

    @Test
    @DisplayName("未批准模型即使制品完整也不得执行")
    void shouldRejectUnapprovedModel() {
        ModelExecutionException exception = assertThrows(ModelExecutionException.class,
            () -> executor.execute(new ModelExecutionRequest(metadata(artifact, false), artifact, inputs("30"))));

        assertTrue(exception.getMessage().contains("尚未批准"));
    }

    @Test
    @DisplayName("制品内容篡改导致 SHA-256 不匹配并阻止执行")
    void shouldRejectTamperedArtifact() {
        String tampered = artifact.replace("500.125", "500.126");

        ModelExecutionException exception = assertThrows(ModelExecutionException.class,
            () -> executor.execute(new ModelExecutionRequest(metadata(artifact, true), tampered, inputs("30"))));

        assertTrue(exception.getMessage().contains("哈希不匹配"));
    }

    @Test
    @DisplayName("执行不修改输入 Map、键、真实零值或数值精度")
    void shouldKeepInputMapUnchanged() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("age", new BigDecimal("30.00"));
        input.put("debt", new BigDecimal("0.00"));
        input.put("region", "MX");
        input.put("unused", null);
        Map<String, Object> snapshot = new LinkedHashMap<>(input);

        ModelExecutionResult result = executor.execute(request(artifact, input));

        assertAll(
            () -> assertEquals(snapshot, input),
            () -> assertEquals(new BigDecimal("0.00"), input.get("debt")),
            () -> assertEquals(4, input.size()),
            () -> assertDecimal("530.85", result.score()),
            () -> assertThrows(UnsupportedOperationException.class, () -> result.contributions().clear()),
            () -> assertThrows(UnsupportedOperationException.class, () -> result.reasonCodes().clear())
        );
    }

    @Test
    @DisplayName("HALF_UP 仅在最终分数执行，边界值按配置进位")
    void shouldRoundOnlyFinalScore() {
        String roundingArtifact = artifact.replace("\"baseScore\": \"500.125\"",
            "\"baseScore\": \"499.9935\"");
        String halfDownArtifact = roundingArtifact.replace("\"roundingMode\": \"HALF_UP\"",
            "\"roundingMode\": \"HALF_DOWN\"");

        ModelExecutionResult halfUp = executor.execute(request(roundingArtifact, inputs("30")));
        ModelExecutionResult halfDown = executor.execute(request(halfDownArtifact, inputs("30")));

        assertDecimal("530.72", halfUp.score());
        assertDecimal("530.71", halfDown.score());
        assertDecimal("30.1665", halfUp.contributions().get(0).contribution());
    }

    private ModelExecutionRequest request(String content, Map<String, ?> inputs) {
        return new ModelExecutionRequest(metadata(content, true), content, inputs);
    }

    private ModelMetadata metadata(String content, boolean approved) {
        return new ModelMetadata("application-score", "SCORECARD", "v1.0.0",
            "application-variables", "v3", EncryptUtils.encryptBySha256(content), approved);
    }

    private Map<String, Object> inputs(String age) {
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("age", new BigDecimal(age));
        inputs.put("debt", BigDecimal.ZERO);
        inputs.put("region", "MX");
        return inputs;
    }

    private void assertDecimal(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
            () -> "期望 " + expected + "，实际 " + actual);
    }

    private String defaultArtifact() {
        return """
            {
              "baseScore": "500.125",
              "scale": 2,
              "roundingMode": "HALF_UP",
              "variables": [
                {
                  "code": "age",
                  "weight": "1.5",
                  "missing": {"action": "USE_DEFAULT", "value": "30", "reasonCode": "AGE_MISSING"},
                  "bins": [
                    {"code": "YOUNG", "lower": "18", "upper": "25", "score": "-5", "reasonCode": "AGE_YOUNG"},
                    {"code": "PRIME", "lower": "25", "upper": "40", "score": "20.111", "reasonCode": "AGE_PRIME"},
                    {"code": "SENIOR", "lower": "40", "score": "-15", "reasonCode": "AGE_SENIOR"}
                  ]
                },
                {
                  "code": "debt",
                  "weight": "0.5",
                  "missing": {"action": "USE_SCORE", "score": "-20", "reasonCode": "DEBT_MISSING"},
                  "bins": [
                    {"code": "LOW", "upper": "0.1", "score": "-10", "reasonCode": "DEBT_LOW"},
                    {"code": "HIGH", "lower": "0.1", "score": "30", "reasonCode": "DEBT_HIGH"}
                  ]
                },
                {
                  "code": "region",
                  "weight": "1",
                  "missing": {"action": "FAIL"},
                  "bins": [
                    {"code": "MX", "values": ["MX"], "score": "5.555", "reasonCode": "REGION_MX"},
                    {"code": "OTHER", "values": ["OTHER"], "score": "-2", "reasonCode": "REGION_OTHER"}
                  ]
                }
              ],
              "grades": [
                {"grade": "LOW", "upper": "500"},
                {"grade": "MEDIUM", "lower": "500", "upper": "600"},
                {"grade": "HIGH", "lower": "600"}
              ]
            }
            """;
    }
}
