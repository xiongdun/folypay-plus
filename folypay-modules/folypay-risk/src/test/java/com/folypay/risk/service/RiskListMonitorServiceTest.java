package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskListFeatureWide;
import com.folypay.risk.domain.RiskListHitFact;
import com.folypay.risk.domain.RiskListInstitutionDim;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("名单运营监控：命中分布、机构贡献漂移、稳定性告警与单笔解释")
class RiskListMonitorServiceTest {

    private final RiskListEffectEvaluationService effectEvaluationService = new RiskListEffectEvaluationService();
    private final RiskListMonitorService monitorService = new RiskListMonitorService(effectEvaluationService);
    private final LocalDateTime asOf = LocalDateTime.of(2026, 12, 1, 0, 0);

    @Test
    @DisplayName("统计覆盖与命中分布，并在渠道质量恶化、机构漂移和 PSI/误杀波动时告警")
    void shouldReportDistributionAndAlerts() {
        LocalDateTime queryTime = asOf.minusDays(1);
        List<ListMonitorQuery> queries = List.of(
            new ListMonitorQuery("S1", queryTime, true, true, "APP", "INST_A", "CASH", "QUERY", false),
            new ListMonitorQuery("S2", queryTime, true, true, "APP", "INST_B", "LOAN", "OVERDUE", true),
            new ListMonitorQuery("S3", queryTime, true, true, "APP", "INST_B", "LOAN", "OVERDUE", true),
            new ListMonitorQuery("S4", queryTime, true, false, "WEB", null, null, null, null),
            new ListMonitorQuery("S5", queryTime, false, false, "WEB", null, null, null, null),
            new ListMonitorQuery("S6", asOf.plusDays(1), true, true, "APP", "INST_A", "CASH", "QUERY", false)
        );
        List<ListEffectSample> samples = List.of(
            sample("S1", true, "GOOD", "0", "300", "5"),
            sample("S2", true, "BAD", "1000", "0", "5"),
            sample("S3", true, "BAD", "800", "0", "5"),
            sample("N1", false, "GOOD", "0", "0", "0"),
            sample("N2", false, "GOOD", "0", "0", "0")
        );
        ListMonitorBaseline baseline = new ListMonitorBaseline(
            Map.of("APP", new BigDecimal("0.50"), "WEB", new BigDecimal("0.10")),
            Map.of("APP", new BigDecimal("0.30")),
            Map.of("INST_A", new BigDecimal("0.80"), "INST_B", new BigDecimal("0.20")),
            new BigDecimal("0.10"), new BigDecimal("0.25"), new BigDecimal("0.10"),
            new BigDecimal("0.10"), new BigDecimal("0.15"), new BigDecimal("0.05"));

        ListMonitorSnapshot snapshot = monitorService.snapshot(queries, samples, baseline, asOf);

        assertAll(
            () -> assertEquals(5, snapshot.totalQueries()),
            () -> assertEquals(4, snapshot.consultedQueries()),
            () -> assertEquals(0, new BigDecimal("0.8000").compareTo(snapshot.coverageRate())),
            () -> assertEquals(3, snapshot.hitQueries()),
            () -> assertEquals(0, new BigDecimal("0.6000").compareTo(snapshot.hitRate())),
            () -> assertEquals(Map.of("APP", 3L, "WEB", 2L), snapshot.channelDistribution()),
            () -> assertEquals(Map.of("INST_A", 1L, "INST_B", 2L), snapshot.institutionDistribution()),
            () -> assertEquals(Map.of("CASH", 1L, "LOAN", 2L), snapshot.productDistribution()),
            () -> assertEquals(Map.of("QUERY", 1L, "OVERDUE", 2L), snapshot.hitTypeDistribution()),
            () -> assertEquals(0, new BigDecimal("0.3333").compareTo(snapshot.institutionContribution().get("INST_A"))),
            () -> assertEquals(0, new BigDecimal("0.6667").compareTo(snapshot.institutionContribution().get("INST_B"))),
            () -> assertEquals(0, new BigDecimal("-0.4667").compareTo(
                snapshot.institutionContributionDrift().get("INST_A"))),
            () -> assertEquals(0, new BigDecimal("0.4667").compareTo(
                snapshot.institutionContributionDrift().get("INST_B"))),
            () -> assertEquals(0, new BigDecimal("0.6667").compareTo(
                snapshot.channelMetrics().get("APP").hitOverdueRate())),
            () -> assertEquals(0, new BigDecimal("0.6667").compareTo(snapshot.hitOverdueRate())),
            () -> assertEquals(0, new BigDecimal("0.3333").compareTo(snapshot.falsePositiveRate())),
            () -> assertTrue(snapshot.psi().compareTo(new BigDecimal("0.25")) > 0,
                () -> "PSI=" + snapshot.psi()),
            () -> assertTrue(snapshot.alerts().stream().anyMatch(a -> "CHANNEL_HIT_RATE_SPIKE".equals(a.code()))),
            () -> assertTrue(snapshot.alerts().stream().anyMatch(a -> "CHANNEL_OVERDUE_RATE_SPIKE".equals(a.code()))),
            () -> assertEquals(2, snapshot.alerts().stream()
                .filter(a -> "INSTITUTION_CONTRIBUTION_DRIFT".equals(a.code())).count()),
            () -> assertTrue(snapshot.alerts().stream().anyMatch(a -> "PSI_DRIFT".equals(a.code()))),
            () -> assertTrue(snapshot.alerts().stream().anyMatch(a -> "FALSE_POSITIVE_FLUCTUATION".equals(a.code())))
        );
    }

    @Test
    @DisplayName("与基线一致时不产生告警")
    void shouldNotAlertWhenMetricsMatchBaseline() {
        LocalDateTime queryTime = asOf.minusDays(1);
        List<ListMonitorQuery> queries = List.of(
            new ListMonitorQuery("S1", queryTime, true, true, "WEB", "INST_A", "CASH", "QUERY", false),
            new ListMonitorQuery("S2", queryTime, true, true, "WEB", "INST_A", "CASH", "QUERY", false),
            new ListMonitorQuery("S3", queryTime, true, false, "WEB", null, null, null, null),
            new ListMonitorQuery("S4", queryTime, true, false, "WEB", null, null, null, null)
        );
        ListMonitorBaseline baseline = new ListMonitorBaseline(
            Map.of("WEB", new BigDecimal("0.50")),
            Map.of("WEB", new BigDecimal("0.00")),
            Map.of("INST_A", BigDecimal.ONE),
            BigDecimal.ZERO, new BigDecimal("0.25"), new BigDecimal("0.10"),
            new BigDecimal("0.10"), new BigDecimal("0.15"), new BigDecimal("0.05"));

        ListMonitorSnapshot snapshot = monitorService.snapshot(queries, List.of(), baseline, asOf);

        assertAll(
            () -> assertEquals(0, new BigDecimal("0.5000").compareTo(snapshot.hitRate())),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(snapshot.psi())),
            () -> assertTrue(snapshot.alerts().isEmpty(), () -> "alerts=" + snapshot.alerts())
        );
    }

    @Test
    @DisplayName("单笔解释返回命中来源、机构层级、状态、时间、严重度、等级、权重版本与触发动作")
    void shouldExplainSingleApplicationAction() {
        RiskListHitFactService hitFactService = mock(RiskListHitFactService.class);
        RiskListFeatureScoringService scoringService = mock(RiskListFeatureScoringService.class);
        RiskListDimensionService dimensionService = mock(RiskListDimensionService.class);
        RiskListExplanationService service = new RiskListExplanationService(hitFactService, scoringService,
            new RiskListActionMatrixService(), dimensionService);
        LocalDateTime decisionTime = LocalDateTime.of(2026, 11, 20, 10, 0);
        RiskListHitFact hit = new RiskListHitFact();
        hit.setHitFactId(501L);
        hit.setSourceType("THIRD_PARTY");
        hit.setSourceRef("bureau-sync-1");
        hit.setInstitutionCode("BUREAU_X");
        hit.setProductCode("CASH");
        hit.setHitType("OVERDUE");
        hit.setHitStatus("ACTIVE");
        hit.setHitTime(decisionTime.minusDays(5));
        hit.setAvailableTime(decisionTime.minusDays(5));
        hit.setSeverity("HIGH");
        hit.setOverdueDays(45);
        hit.setAmount(new BigDecimal("12000"));
        hit.setCurrency("MXN");
        RiskListInstitutionDim institution = new RiskListInstitutionDim();
        institution.setInstitutionCode("BUREAU_X");
        institution.setInstitutionName("征信联合机构");
        institution.setInstitutionLevel("HEAD");
        RiskListFeatureWide feature = new RiskListFeatureWide();
        feature.setFeatureId(77L);
        feature.setScoringVersion("V1");
        feature.setListLevel("E");
        feature.setRawScore(new BigDecimal("75.000000"));
        feature.setTier1HitCount(1);
        feature.setRecentHitDays(5);
        feature.setMaxSeverity("HIGH");
        RiskListScoreResult.ScoreWeights weights = new RiskListScoreResult.ScoreWeights("V1",
            new BigDecimal("0.35"), new BigDecimal("0.35"), new BigDecimal("0.20"), new BigDecimal("0.10"), 90,
            new BigDecimal("15"), new BigDecimal("30"), new BigDecimal("50"), new BigDecimal("70"));
        when(hitFactService.queryBySubject("CUSTOMER", "cust-hash", decisionTime)).thenReturn(List.of(hit));
        when(scoringService.latestFeature("CUSTOMER", "cust-hash", decisionTime, null)).thenReturn(feature);
        when(scoringService.weights("V1")).thenReturn(weights);
        when(dimensionService.institutionByCode("BUREAU_X")).thenReturn(institution);

        RiskListExplanation explanation = service.explain("customer", "cust-hash", decisionTime, "cash", true,
            false, new BigDecimal("5000"));

        assertAll(
            () -> assertEquals("CUSTOMER", explanation.subjectType()),
            () -> assertEquals("E", explanation.listLevel()),
            () -> assertEquals("V1", explanation.scoringVersion()),
            () -> assertEquals("V1", explanation.scoringWeights().version()),
            () -> assertEquals(77L, explanation.featureId()),
            () -> assertEquals(RiskListActionMatrixService.MANUAL_REVIEW, explanation.primaryAction()),
            () -> assertTrue(explanation.actions().contains(RiskListActionMatrixService.REJECT)),
            () -> assertTrue(explanation.rejectCandidate()),
            () -> assertEquals("V1:77", explanation.evidenceVersion()),
            () -> assertEquals(1, explanation.hits().size()),
            () -> assertEquals("THIRD_PARTY", explanation.hits().getFirst().sourceType()),
            () -> assertEquals("bureau-sync-1", explanation.hits().getFirst().sourceRef()),
            () -> assertEquals("HEAD", explanation.hits().getFirst().institutionLevel()),
            () -> assertEquals("征信联合机构", explanation.hits().getFirst().institutionName()),
            () -> assertEquals("ACTIVE", explanation.hits().getFirst().hitStatus()),
            () -> assertEquals("HIGH", explanation.hits().getFirst().severity()),
            () -> assertEquals(decisionTime.minusDays(5), explanation.hits().getFirst().hitTime())
        );
    }

    @Test
    @DisplayName("缺少评分特征或时点时拒绝单笔解释")
    void shouldRejectExplanationWithoutFeature() {
        RiskListHitFactService hitFactService = mock(RiskListHitFactService.class);
        RiskListFeatureScoringService scoringService = mock(RiskListFeatureScoringService.class);
        RiskListExplanationService service = new RiskListExplanationService(hitFactService, scoringService,
            new RiskListActionMatrixService(), mock(RiskListDimensionService.class));
        LocalDateTime decisionTime = LocalDateTime.of(2026, 11, 20, 10, 0);
        when(hitFactService.queryBySubject(eq("CUSTOMER"), eq("missing"), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(scoringService.latestFeature("CUSTOMER", "missing", decisionTime, null)).thenReturn(null);

        assertAll(
            () -> assertThrows(ServiceException.class, () -> service.explain("CUSTOMER", "missing", decisionTime,
                "CASH", false, false, BigDecimal.TEN)),
            () -> assertThrows(ServiceException.class, () -> service.explain("CUSTOMER", "missing", null,
                "CASH", false, false, BigDecimal.TEN))
        );
    }

    private ListEffectSample sample(String key, boolean hit, String flag, String expectedLoss, String revenue,
                                    String cost) {
        return new ListEffectSample(key, "2026-11", hit, true, flag, true, asOf.minusDays(10),
            new BigDecimal(expectedLoss), new BigDecimal(revenue), new BigDecimal(cost));
    }
}
