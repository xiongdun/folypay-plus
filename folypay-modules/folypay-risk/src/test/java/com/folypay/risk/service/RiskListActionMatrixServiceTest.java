package com.folypay.risk.service;

import com.folypay.risk.core.datasource.FeatureValueOfflineVariableRepository;
import com.folypay.risk.core.variable.VariableSnapshot;
import com.folypay.risk.domain.RiskListFeatureWide;
import com.folypay.risk.enums.MissingReason;
import com.folypay.risk.mapper.RiskFeatureValueMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("名单等级与产品动作矩阵及策略变量接入")
class RiskListActionMatrixServiceTest {

    private final RiskListActionMatrixService service = new RiskListActionMatrixService();

    @Test
    @DisplayName("按 A-E 等级与产品形态输出差异化动作")
    void shouldOutputActionsByLevelAndProductShape() {
        ListActionDecision a = service.evaluate(feature("A"), "CASH", false, false, new BigDecimal("5000"));
        ListActionDecision b = service.evaluate(feature("B"), "CASH", false, false, new BigDecimal("5000"));
        ListActionDecision c = service.evaluate(feature("C"), "INSTALLMENT", false, false, new BigDecimal("5000"));
        ListActionDecision dCash = service.evaluate(feature("D"), "CASH", false, false, new BigDecimal("5000"));
        ListActionDecision dInstallment = service.evaluate(feature("D"), "INSTALLMENT", false, false,
            new BigDecimal("5000"));

        assertAll(
            () -> assertEquals(RiskListActionMatrixService.NORMAL_APPROVE, a.primaryAction()),
            () -> assertEquals(1, a.actions().size()),
            () -> assertFalse(a.rejectCandidate()),
            () -> assertEquals(RiskListActionMatrixService.OBSERVE, b.primaryAction()),
            () -> assertTrue(b.actions().containsAll(java.util.List.of(
                RiskListActionMatrixService.OBSERVE, RiskListActionMatrixService.MODEL_INPUT))),
            () -> assertEquals(RiskListActionMatrixService.STEP_UP, c.primaryAction()),
            () -> assertTrue(c.actions().contains(RiskListActionMatrixService.OBSERVE)),
            () -> assertEquals(RiskListActionMatrixService.REDUCE_LIMIT, dCash.primaryAction()),
            () -> assertTrue(dCash.actions().contains(RiskListActionMatrixService.SMALL_TRIAL)),
            () -> assertTrue(dInstallment.actions().contains(RiskListActionMatrixService.SHORTEN_TERM)),
            () -> assertFalse(dInstallment.actions().contains(RiskListActionMatrixService.SMALL_TRIAL))
        );
    }

    @Test
    @DisplayName("E 级拒绝候选按当前逾期、确认欺诈与金额分层，不一刀切拒绝")
    void shouldTreatELevelRejectAsCandidateNotAutomatic() {
        ListActionDecision plainE = service.evaluate(feature("E"), "CASH", false, false, new BigDecimal("5000"));
        ListActionDecision overdueE = service.evaluate(feature("E"), "CASH", true, false, new BigDecimal("5000"));
        ListActionDecision fraudLow = service.evaluate(feature("E"), "CASH", false, true, new BigDecimal("3000"));
        ListActionDecision fraudHigh = service.evaluate(feature("E"), "INSTALLMENT", false, true,
            new BigDecimal("15000"));

        assertAll(
            () -> assertFalse(plainE.rejectCandidate()),
            () -> assertEquals(RiskListActionMatrixService.MANUAL_REVIEW, plainE.primaryAction()),
            () -> assertTrue(overdueE.rejectCandidate()),
            () -> assertEquals(RiskListActionMatrixService.MANUAL_REVIEW, overdueE.primaryAction()),
            () -> assertFalse(overdueE.allowHardReject()),
            () -> assertTrue(overdueE.actions().containsAll(java.util.List.of(
                RiskListActionMatrixService.REJECT, RiskListActionMatrixService.STRONG_STEP_UP,
                RiskListActionMatrixService.MANUAL_REVIEW))),
            () -> assertTrue(fraudLow.rejectCandidate()),
            () -> assertEquals(RiskListActionMatrixService.STRONG_STEP_UP, fraudLow.primaryAction()),
            () -> assertFalse(fraudLow.allowHardReject()),
            () -> assertEquals(RiskListActionMatrixService.REJECT, fraudHigh.primaryAction()),
            () -> assertTrue(fraudHigh.allowHardReject()),
            () -> assertEquals("V1:99", fraudHigh.evidenceVersion()),
            () -> assertEquals("V1", fraudHigh.scoringVersion()),
            () -> assertEquals(99L, fraudHigh.featureId())
        );
    }

    @Test
    @DisplayName("名单宽表变量可在策略离线解析中读取且版本与快照时点固定")
    void shouldExposeListVariablesThroughOfflineRepository() {
        RiskListFeatureScoringService scoringService = mock(RiskListFeatureScoringService.class);
        RiskListFeatureWide feature = feature("C");
        feature.setRawScore(new BigDecimal("45.123456"));
        feature.setTier1HitCount(2);
        feature.setRecentHitDays(7);
        feature.setMaxSeverity("HIGH");
        LocalDateTime asOfLocal = LocalDateTime.of(2026, 10, 15, 12, 0);
        Instant asOf = asOfLocal.toInstant(ZoneOffset.UTC);
        when(scoringService.latestFeature("CUSTOMER", "cust-hash", asOfLocal, null)).thenReturn(feature);
        when(scoringService.variables(feature)).thenReturn(Map.of(
            "listLevel", "C", "listScore", feature.getRawScore(), "listTier1HitCount", 2,
            "listRecentHitDays", 7, "listMaxSeverity", "HIGH"));
        FeatureValueOfflineVariableRepository repository = new FeatureValueOfflineVariableRepository(
            mock(RiskFeatureValueMapper.class), null, scoringService);
        String subjectKey = "CUSTOMER:cust-hash";

        VariableSnapshot level = repository.findAsOf("listLevel", "V1", subjectKey, "OFF-V1", asOf);
        VariableSnapshot score = repository.findAsOf("listScore", "V1", subjectKey, "OFF-V1", asOf);
        VariableSnapshot missing = repository.findAsOf("listScore", "V1", "CUSTOMER:missing", "OFF-V1", asOf);
        VariableSnapshot nonCustomer = repository.findAsOf("listScore", "V1", "DEVICE:dev-hash", "OFF-V1", asOf);

        assertAll(
            () -> assertEquals("C", level.value()),
            () -> assertEquals(asOf, level.availableTime()),
            () -> assertEquals(0, feature.getRawScore().compareTo((BigDecimal) score.value())),
            () -> assertEquals(MissingReason.NOT_COLLECTED, missing.missingReason()),
            () -> assertEquals(MissingReason.NOT_APPLICABLE, nonCustomer.missingReason())
        );
    }

    @Test
    @DisplayName("缺少等级或非法等级时拒绝计算动作")
    void shouldRejectInvalidFeature() {
        assertThrows(RuntimeException.class, () -> service.evaluate(null, "CASH", false, false, BigDecimal.ONE));
        RiskListFeatureWide invalid = feature("X");
        assertThrows(RuntimeException.class, () -> service.evaluate(invalid, "CASH", false, false, BigDecimal.ONE));
    }

    private RiskListFeatureWide feature(String level) {
        RiskListFeatureWide feature = new RiskListFeatureWide();
        feature.setFeatureId(99L);
        feature.setScoringVersion("V1");
        feature.setListLevel(level);
        feature.setSubjectType("CUSTOMER");
        feature.setSubjectHash("cust-hash");
        return feature;
    }
}
