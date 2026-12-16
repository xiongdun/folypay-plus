package com.folypay.risk.core.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("模型分布、输入质量和成熟效果监控")
class ModelMonitoringCalculatorTest {

    private final ModelMonitoringCalculator calculator = new ModelMonitoringCalculator();

    @Test
    @DisplayName("稳定分布及完美区分的成熟样本不产生告警")
    void shouldPassStableWindowWithMaturePerformance() {
        ModelMonitoringReport report = calculator.calculate(window(List.of(
            observation("0.10", "0.10", "MATURE", "GOOD", false, false),
            observation("0.20", "0.20", "MATURE", "GOOD", false, false),
            observation("0.80", "0.80", "MATURE", "BAD", false, false),
            observation("0.90", "0.90", "MATURE", "BAD", false, false)
        )));

        assertAll(
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(report.scorePsi())),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(report.inputMissingRate())),
            () -> assertEquals(4, report.matureSampleCount()),
            () -> assertEquals(0, new BigDecimal("0.5").compareTo(report.matureBadRate())),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(report.matureAuc())),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(report.matureKs())),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(report.calibrationError())),
            () -> assertTrue(report.alerts().isEmpty()),
            () -> assertFalse(report.evaluationTaskRequired())
        );
    }

    @Test
    @DisplayName("评分PSI和输入缺失率越界触发告警及评估任务")
    void shouldAlertOnDriftAndInputQuality() {
        List<ModelPerformanceObservation> current = new ArrayList<>();
        current.add(observation("0.95", null, "IMMATURE", "INDETERMINATE", true, false));
        current.add(observation("0.96", null, "IMMATURE", "INDETERMINATE", true, false));
        current.add(observation("0.97", null, "IMMATURE", "INDETERMINATE", false, false));
        current.add(observation("0.98", null, "IMMATURE", "INDETERMINATE", false, false));

        ModelMonitoringReport report = calculator.calculate(window(current));

        assertAll(
            () -> assertTrue(report.scorePsi().compareTo(new BigDecimal("0.10")) > 0),
            () -> assertEquals(0, new BigDecimal("0.5").compareTo(report.inputMissingRate())),
            () -> assertTrue(report.alerts().contains("SCORE_PSI_EXCEEDED")),
            () -> assertTrue(report.alerts().contains("INPUT_MISSING_RATE_EXCEEDED")),
            () -> assertTrue(report.evaluationTaskRequired())
        );
    }

    @Test
    @DisplayName("未成熟、失效、不确定和拒绝推断均不计入成熟好坏样本")
    void shouldExcludeImmatureInvalidAndRejectedSamples() {
        ModelMonitoringReport report = calculator.calculate(window(List.of(
            observation("0.10", "0.10", "MATURE", "GOOD", false, false),
            observation("0.90", "0.90", "MATURE", "BAD", false, false),
            observation("0.99", "0.99", "IMMATURE", "BAD", false, false),
            observation("0.98", "0.98", "INVALID", "BAD", false, false),
            observation("0.97", "0.97", "MATURE", "INDETERMINATE", false, false),
            observation("0.96", "0.96", "MATURE", "BAD", false, true)
        )));

        assertAll(
            () -> assertEquals(2, report.matureSampleCount()),
            () -> assertEquals(0, new BigDecimal("0.5").compareTo(report.matureBadRate())),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(report.matureAuc())),
            () -> assertFalse(report.alerts().contains("MATURE_SAMPLE_INSUFFICIENT"))
        );
    }

    @Test
    @DisplayName("成熟标签上的区分度下降触发AUC和KS告警")
    void shouldAlertOnMatureDiscriminationDegradation() {
        ModelMonitoringReport report = calculator.calculate(window(List.of(
            observation("0.50", "0.50", "MATURE", "GOOD", false, false),
            observation("0.50", "0.50", "MATURE", "GOOD", false, false),
            observation("0.50", "0.50", "MATURE", "BAD", false, false),
            observation("0.50", "0.50", "MATURE", "BAD", false, false)
        )));

        assertAll(
            () -> assertEquals(0, new BigDecimal("0.5").compareTo(report.matureAuc())),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(report.matureKs())),
            () -> assertTrue(report.alerts().contains("MATURE_AUC_BELOW_GATE")),
            () -> assertTrue(report.alerts().contains("MATURE_KS_BELOW_GATE")),
            () -> assertTrue(report.evaluationTaskRequired())
        );
    }

    private ModelMonitoringWindow window(List<ModelPerformanceObservation> current) {
        return new ModelMonitoringWindow(1L, List.of(
            new BigDecimal("0.10"), new BigDecimal("0.20"), new BigDecimal("0.80"), new BigDecimal("0.90")),
            current, new BigDecimal("0.10"), new BigDecimal("0.20"), new BigDecimal("0.70"),
            new BigDecimal("0.20"), new BigDecimal("0.05"));
    }

    private ModelPerformanceObservation observation(String score, String probability, String status,
                                                     String labelType, boolean missing, boolean rejectInference) {
        return new ModelPerformanceObservation(new BigDecimal(score), probability == null ? null : new BigDecimal(probability),
            status, labelType, missing, rejectInference);
    }
}
