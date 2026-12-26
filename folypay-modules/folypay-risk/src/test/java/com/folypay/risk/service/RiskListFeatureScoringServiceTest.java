package com.folypay.risk.service;

import com.folypay.risk.domain.RiskListFeatureWide;
import com.folypay.risk.domain.RiskListHitFact;
import com.folypay.risk.domain.RiskListInstitutionDim;
import com.folypay.risk.mapper.RiskListFeatureWideMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("名单特征宽表与版本化评分：分层计数、A-E 等级与版本变更")
class RiskListFeatureScoringServiceTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final LocalDateTime snapshotTime = LocalDateTime.of(2026, 10, 15, 12, 0);
    private final Map<String, RiskListFeatureWide> store = new LinkedHashMap<>();
    private RiskListHitFactService hitFactService;
    private RiskListDimensionService dimensionService;
    private RiskListFeatureWideMapper featureMapper;
    private RiskListFeatureScoringService service;

    @BeforeEach
    void setUp() {
        hitFactService = mock(RiskListHitFactService.class);
        dimensionService = mock(RiskListDimensionService.class);
        featureMapper = mock(RiskListFeatureWideMapper.class);
        when(dimensionService.institutionByCode("HEAD")).thenReturn(institution("HEAD", "0.95"));
        when(dimensionService.institutionByCode("MID")).thenReturn(institution("MID", "0.66"));
        when(dimensionService.institutionByCode("TAIL")).thenReturn(institution("TAIL", "0.25"));
        when(dimensionService.productSimilarity(anyString(), anyString())).thenAnswer(invocation -> {
            String hitCode = invocation.getArgument(1);
            if ("CASH_A".equals(hitCode)) {
                return new BigDecimal("1.000000");
            }
            if ("INST_A".equals(hitCode)) {
                return new BigDecimal("0.550000");
            }
            return new BigDecimal("0.350000");
        });
        when(featureMapper.selectByUnique(anyString(), anyString(), any(LocalDateTime.class), anyString()))
            .thenAnswer(invocation -> store.get(key(invocation.getArgument(0), invocation.getArgument(1),
                invocation.getArgument(2), invocation.getArgument(3))));
        when(featureMapper.insert(any(RiskListFeatureWide.class))).thenAnswer(invocation -> {
            RiskListFeatureWide feature = invocation.getArgument(0);
            assertNotNull(feature.getFeatureId());
            store.put(key(feature.getSubjectType(), feature.getSubjectHash(), feature.getSnapshotTime(),
                feature.getScoringVersion()), feature);
            return 1;
        });
        service = new RiskListFeatureScoringService(hitFactService, dimensionService, featureMapper, jsonMapper);
    }

    @Test
    @DisplayName("按可信度、严重度、时间衰减与产品相似度评分并输出分层计数与明细")
    void shouldScoreHitsWithTierCountsAndDetailBreakdown() {
        when(hitFactService.queryBySubject("CUSTOMER", "cust-hash", snapshotTime)).thenReturn(List.of(
            hit(1L, "CURRENT_OVERDUE", "ACTIVE", "MEDIUM", "MID", "CASH_A", snapshotTime.minusDays(10)),
            hit(2L, "QUERY", "ACTIVE", "LOW", "MID", "INST_A", snapshotTime.minusDays(200)),
            hit(3L, "OVERDUE", "ACTIVE", "LOW", "TAIL", "UNKNOWN_P", snapshotTime.minusDays(5)),
            hit(4L, "OVERDUE", "NORMAL_SETTLED", "CRITICAL", "HEAD", "CASH_A", snapshotTime.minusDays(1))
        ));

        RiskListScoreResult result = service.evaluateAndPersist("CUSTOMER", "cust-hash", "CASH_A", snapshotTime,
            "V1");

        RiskListFeatureWide feature = result.feature();
        Map<String, Object> detail = jsonMapper.readValue(feature.getDetailJson(), Map.class);
        assertAll(
            () -> assertEquals("V1", result.scoringVersion()),
            () -> assertEquals(0, feature.getTier1HitCount()),
            () -> assertEquals(2, feature.getTier2HitCount()),
            () -> assertEquals(1, feature.getTier3HitCount()),
            () -> assertEquals(5, feature.getRecentHitDays()),
            () -> assertEquals("MEDIUM", feature.getMaxSeverity()),
            () -> assertEquals(0, new BigDecimal("0.660000").compareTo(feature.getInstitutionCredibility())),
            () -> assertEquals(0, new BigDecimal("0.633333").compareTo(feature.getProductSimilarity())),
            () -> assertTrue(feature.getRawScore().compareTo(BigDecimal.ZERO) > 0),
            () -> assertTrue(List.of("A", "B", "C", "D", "E").contains(feature.getListLevel())),
            () -> assertEquals("V1", detail.get("scoringVersion")),
            () -> assertEquals(feature.getListLevel(), detail.get("listLevel")),
            () -> assertTrue(detail.get("weights") instanceof Map),
            () -> assertEquals(3, ((List<?>) detail.get("hits")).size()),
            () -> assertEquals(3, feature.getRemark().contains("3") ? 3 : 0)
        );
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> hitDetails = (List<Map<String, Object>>) detail.get("hits");
        assertAll(
            () -> assertEquals("MID", hitDetails.getFirst().get("institutionLevel")),
            () -> assertEquals("MEDIUM", hitDetails.getFirst().get("severity")),
            () -> assertTrue(hitDetails.getFirst().containsKey("decay")),
            () -> assertTrue(hitDetails.getFirst().containsKey("points")),
            () -> assertEquals(2, hitDetails.getFirst().get("tier")),
            () -> assertEquals(3, hitDetails.get(2).get("tier"))
        );
    }

    @Test
    @DisplayName("评分版本变更生成新版本结果且保留历史版本评分")
    void shouldPreserveHistoricalScoresAcrossScoringVersions() {
        when(hitFactService.queryBySubject("CUSTOMER", "cust-hash", snapshotTime)).thenReturn(List.of(
            hit(1L, "CURRENT_OVERDUE", "ACTIVE", "MEDIUM", "MID", "CASH_A", snapshotTime.minusDays(10)),
            hit(2L, "QUERY", "ACTIVE", "LOW", "MID", "INST_A", snapshotTime.minusDays(200)),
            hit(3L, "OVERDUE", "ACTIVE", "LOW", "TAIL", "UNKNOWN_P", snapshotTime.minusDays(5))
        ));

        RiskListScoreResult v1 = service.evaluateAndPersist("CUSTOMER", "cust-hash", "CASH_A", snapshotTime, "V1");
        RiskListScoreResult v2 = service.evaluateAndPersist("CUSTOMER", "cust-hash", "CASH_A", snapshotTime, "V2");
        RiskListScoreResult v1Replay = service.evaluateAndPersist("CUSTOMER", "cust-hash", "CASH_A", snapshotTime,
            "V1");

        verify(featureMapper, times(2)).insert(any(RiskListFeatureWide.class));
        assertAll(
            () -> assertEquals("C", v1.listLevel()),
            () -> assertEquals("B", v2.listLevel()),
            () -> assertEquals("V1", v1.feature().getScoringVersion()),
            () -> assertEquals("V2", v2.feature().getScoringVersion()),
            () -> assertNotEquals(v1.feature().getRawScore(), v2.feature().getRawScore()),
            () -> assertEquals(v1.feature().getRawScore(), v1Replay.feature().getRawScore()),
            () -> assertEquals(v1.feature().getListLevel(), v1Replay.feature().getListLevel()),
            () -> assertEquals(2, store.size())
        );
        assertTrue(v1.feature().getDetailJson().contains("\"scoringVersion\":\"V1\""));
        assertTrue(v2.feature().getDetailJson().contains("\"scoringVersion\":\"V2\""));
    }

    @Test
    @DisplayName("无有效命中返回 A 级与零分，拒绝未知评分版本")
    void shouldReturnLevelAWhenNoActiveHits() {
        when(hitFactService.queryBySubject("CUSTOMER", "clean", snapshotTime)).thenReturn(List.of());

        RiskListScoreResult result = service.evaluateAndPersist("CUSTOMER", "clean", "CASH_A", snapshotTime, "V1");

        assertAll(
            () -> assertEquals("A", result.listLevel()),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(result.feature().getRawScore())),
            () -> assertEquals(0, result.feature().getTier1HitCount()),
            () -> assertEquals("", result.feature().getMaxSeverity()),
            () -> assertTrue(totalVariables(result.feature()).containsKey("listLevel"))
        );
        assertThrows(RuntimeException.class, () -> service.weights("V9"));
    }

    private Map<String, Object> totalVariables(RiskListFeatureWide feature) {
        return service.variables(feature);
    }

    private String key(String subjectType, String subjectHash, LocalDateTime snapshotTime, String version) {
        return subjectType + "|" + subjectHash + "|" + snapshotTime + "|" + version;
    }

    private RiskListInstitutionDim institution(String code, String credibility) {
        RiskListInstitutionDim dim = new RiskListInstitutionDim();
        dim.setInstitutionCode(code);
        dim.setInstitutionLevel(code);
        dim.setInstitutionType("BANK");
        dim.setCredibilityScore(new BigDecimal(credibility));
        return dim;
    }

    private RiskListHitFact hit(Long id, String hitType, String status, String severity, String institutionCode,
                                String productCode, LocalDateTime hitTime) {
        RiskListHitFact hit = new RiskListHitFact();
        hit.setHitFactId(id);
        hit.setSubjectType("CUSTOMER");
        hit.setSubjectHash("cust-hash");
        hit.setHitType(hitType);
        hit.setHitStatus(status);
        hit.setSeverity(severity);
        hit.setInstitutionCode(institutionCode);
        hit.setProductCode(productCode);
        hit.setHitTime(hitTime);
        hit.setAvailableTime(hitTime);
        hit.setIdempotencyKey("idem-" + id);
        return hit;
    }
}
