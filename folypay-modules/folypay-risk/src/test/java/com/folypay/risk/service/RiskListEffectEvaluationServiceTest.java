package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskListHitFact;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("名单效果验证：Lift、误杀率、净收益、PSI、分月 Lift 与防标签泄漏")
class RiskListEffectEvaluationServiceTest {

    private final RiskListEffectEvaluationService service = new RiskListEffectEvaluationService();
    private final LocalDateTime asOf = LocalDateTime.of(2026, 12, 1, 0, 0);

    @Test
    @DisplayName("计算坏账率、Lift、误杀率、净收益与分月 Lift 并排除未成熟灰样和穿越样本")
    void shouldCalculateEffectMetricsExcludingImmatureGreyAndLeakage() {
        List<ListEffectSample> samples = List.of(
            sample("S1", "2026-09", true, true, "BAD", true, asOf.minusDays(80), "1000", "200", "5"),
            sample("S2", "2026-09", true, true, "GOOD", true, asOf.minusDays(75), "0", "300", "5"),
            sample("S3", "2026-10", true, true, "BAD", true, asOf.minusDays(40), "800", "100", "5"),
            sample("S4", "2026-09", false, true, "BAD", true, asOf.minusDays(78), "0", "0", "0"),
            sample("S5", "2026-09", false, true, "GOOD", true, asOf.minusDays(70), "0", "0", "0"),
            sample("S6", "2026-09", false, true, "GOOD", true, asOf.minusDays(65), "0", "0", "0"),
            sample("S7", "2026-10", false, true, "GOOD", true, asOf.minusDays(35), "0", "0", "0"),
            sample("S8", "2026-10", true, false, "GOOD", true, asOf.minusDays(10), "0", "100", "5"),
            sample("S9", "2026-10", true, true, "GREY", true, asOf.minusDays(20), "0", "100", "5"),
            sample("S10", "2026-11", true, true, "GOOD", true, asOf.plusDays(1), "0", "100", "5"),
            sample("S11", "2026-11", true, true, "GOOD", false, asOf.minusDays(2), "0", "100", "5")
        );

        ListEffectMetrics metrics = service.evaluate(samples, asOf);

        assertAll(
            () -> assertEquals(11, metrics.totalSamples()),
            () -> assertEquals(4, metrics.excludedSamples()),
            () -> assertEquals(7, metrics.matureSamples()),
            () -> assertEquals(3, metrics.hitMatureSamples()),
            () -> assertEquals(4, metrics.nonHitMatureSamples()),
            () -> assertEquals(0, new BigDecimal("0.6667").compareTo(metrics.hitBadRate())),
            () -> assertEquals(0, new BigDecimal("0.2500").compareTo(metrics.nonHitBadRate())),
            () -> assertEquals(0, new BigDecimal("2.6667").compareTo(metrics.lift())),
            () -> assertEquals(0, new BigDecimal("0.3333").compareTo(metrics.falsePositiveRate())),
            () -> assertEquals(0, new BigDecimal("1800").compareTo(metrics.avoidedLoss())),
            () -> assertEquals(0, new BigDecimal("300").compareTo(metrics.lostRevenue())),
            () -> assertEquals(0, new BigDecimal("15").compareTo(metrics.queryCost())),
            () -> assertEquals(0, new BigDecimal("1485").compareTo(metrics.netBenefit())),
            () -> assertEquals(2, metrics.monthlyLift().size()),
            () -> assertEquals("2026-09", metrics.monthlyLift().getFirst().month()),
            () -> assertEquals(0, new BigDecimal("1.5000").compareTo(
                metrics.monthlyLift().getFirst().lift())),
            () -> assertEquals("2026-10", metrics.monthlyLift().get(1).month()),
            () -> assertEquals(0, new BigDecimal("99.0000").compareTo(metrics.monthlyLift().get(1).lift()))
        );
    }

    @Test
    @DisplayName("PSI 对相同分布为零，对漂移分布为正")
    void shouldCalculatePopulationStabilityIndex() {
        BigDecimal stable = service.populationStabilityIndex(List.of(new BigDecimal("50"), new BigDecimal("50")),
            List.of(new BigDecimal("50"), new BigDecimal("50")));
        BigDecimal shifted = service.populationStabilityIndex(List.of(new BigDecimal("50"), new BigDecimal("50")),
            List.of(new BigDecimal("70"), new BigDecimal("30")));

        assertAll(
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(stable)),
            () -> assertTrue(shifted.compareTo(BigDecimal.ZERO) > 0),
            () -> assertThrows(ServiceException.class, () -> service.populationStabilityIndex(
                List.of(BigDecimal.ONE), List.of(BigDecimal.ONE, BigDecimal.ONE)))
        );
    }

    @Test
    @DisplayName("第三方回溯按申请时点截断命中事实")
    void shouldFilterHitsByApplicationTime() {
        LocalDateTime appTime = LocalDateTime.of(2026, 9, 1, 0, 0);
        RiskListHitFact before = hit(1L, appTime.minusDays(1), appTime.minusHours(12));
        RiskListHitFact laterAvailable = hit(2L, appTime.minusHours(1), appTime.plusHours(1));
        RiskListHitFact future = hit(3L, appTime.plusDays(1), appTime.plusDays(1));

        List<RiskListHitFact> filtered = service.filterPointInTime(
            List.of(before, laterAvailable, future), appTime);

        assertAll(
            () -> assertEquals(1, filtered.size()),
            () -> assertEquals(1L, filtered.getFirst().getHitFactId())
        );
    }

    @Test
    @DisplayName("禁止向第三方传输还款与逾期等结果标签")
    void shouldRejectResultLabelsInThirdPartyPayload() {
        service.assertNoResultLabels(Map.of("applicationId", "A1", "identityHash", "h1",
            "nested", List.of(Map.of("productCode", "CASH"))));
        assertThrows(ServiceException.class, () -> service.assertNoResultLabels(
            Map.of("applicationId", "A1", "overdueDays", 30)));
        assertThrows(ServiceException.class, () -> service.assertNoResultLabels(
            Map.of("applicationId", "A1", "nested", List.of(Map.of("label", "BAD")))));
        assertThrows(ServiceException.class, () -> service.assertNoResultLabels(
            Map.of("repaymentStatus", "GOOD")));
    }

    private ListEffectSample sample(String key, String month, boolean hit, boolean mature, String flag,
                                    boolean pitValid, LocalDateTime observation, String expectedLoss,
                                    String revenue, String cost) {
        return new ListEffectSample(key, month, hit, mature, flag, pitValid, observation,
            new BigDecimal(expectedLoss), new BigDecimal(revenue), new BigDecimal(cost));
    }

    private RiskListHitFact hit(Long id, LocalDateTime hitTime, LocalDateTime availableTime) {
        RiskListHitFact hit = new RiskListHitFact();
        hit.setHitFactId(id);
        hit.setHitTime(hitTime);
        hit.setAvailableTime(availableTime);
        return hit;
    }
}
