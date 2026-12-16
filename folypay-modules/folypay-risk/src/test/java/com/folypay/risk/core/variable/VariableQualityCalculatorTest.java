package com.folypay.risk.core.variable;

import com.folypay.risk.job.RiskVariableQualityJob;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VariableQualityCalculatorTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");

    @Test
    void presetDifferentSamplesBlockReleaseAndPublishAllQualityAlerts() {
        VariableQualityPolicy policy = new VariableQualityPolicy(new BigDecimal("0.01"), Duration.ofMinutes(10),
            new BigDecimal("0.10"), new BigDecimal("0.10"), new BigDecimal("0.10"),
            BigDecimal.ZERO, new BigDecimal("100"));
        List<VariableQualitySample> samples = List.of(
            sample("same", "10.00", "10.00", NOW.minus(Duration.ofMinutes(1))),
            sample("difference", "20.00", "20.02", NOW.minus(Duration.ofMinutes(1))),
            sample("null", null, "30.00", NOW.minus(Duration.ofMinutes(1))),
            sample("stale", "40.00", "40.00", NOW.minus(Duration.ofHours(2))),
            sample("outlier", "999.00", "999.00", NOW.minus(Duration.ofMinutes(1))));
        List<BigDecimal> baseline = List.of(decimal("0"), decimal("1"), decimal("2"), decimal("3"));
        List<BigDecimal> current = List.of(decimal("90"), decimal("91"), decimal("92"), decimal("93"));
        VariableQualityBatch batch = new VariableQualityBatch("bureauScore", "v2", samples, baseline, current,
            policy, NOW);
        VariableQualityCalculator calculator = new VariableQualityCalculator();
        VariableQualityReport report = calculator.evaluate(batch);

        assertFalse(report.gatePassed());
        assertEquals(List.of("difference", "null"), report.differences().stream()
            .map(VariableDifference::sampleId).toList());
        assertEquals(0, new BigDecimal("0.20000000").compareTo(report.nullRate()));
        assertEquals(0, new BigDecimal("0.20000000").compareTo(report.staleRate()));
        assertEquals(0, new BigDecimal("0.20000000").compareTo(report.outlierRate()));
        assertTrue(report.psi().compareTo(policy.maxPsi()) > 0);
        assertTrue(report.alerts().containsAll(List.of("ONLINE_OFFLINE_MISMATCH", "DATA_STALE",
            "NULL_RATE_EXCEEDED", "OUTLIER_RATE_EXCEEDED", "PSI_DRIFT")));
        VariableQualityGateException exception = assertThrows(VariableQualityGateException.class,
            () -> new VariableQualityReleaseGate().assertAllowed(report));
        assertSame(report, exception.getReport());

        List<VariableQualityReport> published = new ArrayList<>();
        RiskVariableQualityJob job = new RiskVariableQualityJob(calculator, published::add,
            JsonMapper.builder().build());
        assertFalse(job.execute(batch).gatePassed());
        assertEquals(1, published.size());
    }

    @Test
    void zeroIsNotMissingAndStableFreshSamplesPass() {
        VariableQualityPolicy policy = new VariableQualityPolicy(BigDecimal.ZERO, Duration.ofHours(1),
            BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("0.10"), BigDecimal.ZERO, new BigDecimal("100"));
        List<VariableQualitySample> samples = List.of(sample("zero", "0", "0", NOW),
            sample("ten", "10", "10", NOW));
        List<BigDecimal> distribution = List.of(decimal("0"), decimal("10"));
        VariableQualityReport report = new VariableQualityCalculator().evaluate(new VariableQualityBatch("count",
            "v1", samples, distribution, distribution, policy, NOW));

        assertTrue(report.gatePassed(), report.alerts().toString());
        assertEquals(0, BigDecimal.ZERO.compareTo(report.nullRate()));
        assertEquals(0, BigDecimal.ZERO.compareTo(report.psi()));
        assertDoesNotThrow(() -> new VariableQualityReleaseGate().assertAllowed(report));
    }

    @Test
    void freshOnlineValueDoesNotHideStaleOfflineValue() {
        VariableQualityPolicy policy = new VariableQualityPolicy(BigDecimal.ZERO, Duration.ofHours(1),
            BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("0.10"), BigDecimal.ZERO, new BigDecimal("100"));
        VariableQualitySample sample = new VariableQualitySample("offline-stale", BigDecimal.ONE, BigDecimal.ONE,
            NOW.minus(Duration.ofHours(2)), NOW, NOW.minus(Duration.ofHours(2)));
        VariableQualityReport report = new VariableQualityCalculator().evaluate(new VariableQualityBatch("count",
            "v1", List.of(sample), List.of(BigDecimal.ONE), List.of(BigDecimal.ONE), policy, NOW));

        assertFalse(report.gatePassed());
        assertEquals(0, BigDecimal.ONE.setScale(8).compareTo(report.staleRate()));
        assertTrue(report.alerts().contains("DATA_STALE"));
    }

    private static VariableQualitySample sample(String id, String online, String offline, Instant available) {
        return new VariableQualitySample(id, online == null ? null : decimal(online),
            offline == null ? null : decimal(offline), available.minus(Duration.ofMinutes(1)), available, available);
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
