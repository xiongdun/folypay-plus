package com.folypay.risk.service;

import com.folypay.risk.config.properties.RiskOperationsProperties;
import com.folypay.risk.domain.RiskCollectionOutcome;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.bo.AssetQualityQueryBo;
import com.folypay.risk.domain.vo.AssetQualityDashboardVo;
import com.folypay.risk.domain.vo.AssetQualityMetricVo;
import com.folypay.risk.domain.vo.AssetQualityVersionVo;
import com.folypay.risk.mapper.RiskCollectionOutcomeMapper;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssetQualityMetricsServiceTest {

    @Mock
    private RiskDecisionMapper decisionMapper;
    @Mock
    private RiskSampleMapper sampleMapper;
    @Mock
    private RiskSampleLabelMapper labelMapper;
    @Mock
    private RiskDecisionModelMapper decisionModelMapper;
    @Mock
    private RiskCollectionOutcomeMapper outcomeMapper;

    @Test
    void shouldCalculateMatureFpdVintageMobAndVersionAttribution() {
        LocalDateTime asOf = LocalDateTime.of(2026, 12, 26, 0, 0);
        when(decisionMapper.selectList(any())).thenReturn(List.of(
            decision(1L, 1L, "V2", "R1", "VS1", LocalDateTime.of(2026, 9, 1, 10, 0)),
            decision(2L, 1L, "V2", "R1", "VS1", LocalDateTime.of(2026, 12, 20, 10, 0)),
            decision(3L, 2L, "V1", "R0", "VS0", LocalDateTime.of(2026, 9, 1, 10, 0))));
        when(sampleMapper.selectList(any())).thenReturn(List.of(
            sample(11L, 1L, LocalDateTime.of(2026, 9, 1, 10, 0), LocalDateTime.of(2026, 11, 15, 0, 0)),
            sample(12L, 2L, LocalDateTime.of(2026, 12, 20, 10, 0), LocalDateTime.of(2027, 2, 20, 0, 0)),
            sample(13L, 3L, LocalDateTime.of(2026, 9, 1, 10, 0), LocalDateTime.of(2026, 11, 15, 0, 0))));
        when(labelMapper.selectList(any())).thenReturn(List.of(
            label(11L, "FPD7", 1, "1"),
            label(11L, "FPD30", 1, "1"),
            label(11L, "FPD60", 0, "0"),
            label(11L, "OVERDUE", 15, "1"),
            label(11L, "EVER_DPD", 30, "30"),
            label(12L, "FPD7", 0, "0"),
            label(13L, "FPD30", 1, "1")));
        RiskDecisionModel model = new RiskDecisionModel();
        model.setDecisionId(1L);
        model.setModelCode("M1");
        model.setModelVersion("2");
        when(decisionModelMapper.selectList(any())).thenReturn(List.of(model));
        RiskCollectionOutcome outcome = new RiskCollectionOutcome();
        outcome.setStrategyVersion("V2");
        outcome.setObservationEndTime(LocalDateTime.of(2026, 11, 1, 0, 0));
        outcome.setRecoveredAmount(new BigDecimal("300"));
        outcome.setOverdueAmount(new BigDecimal("1000"));
        when(outcomeMapper.selectList(any())).thenReturn(List.of(outcome));

        AssetQualityMetricsService service = new AssetQualityMetricsService(decisionMapper, sampleMapper,
            labelMapper, decisionModelMapper, outcomeMapper, new RiskOperationsProperties());
        AssetQualityQueryBo query = new AssetQualityQueryBo();
        query.setAsOfTime(asOf);
        query.setProductId(1L);
        AssetQualityDashboardVo vo = service.query(query);

        Map<String, AssetQualityMetricVo> metrics = vo.getMetrics().stream()
            .collect(Collectors.toMap(AssetQualityMetricVo::getMetricCode, Function.identity()));
        AssetQualityVersionVo version = vo.getVersions().getFirst();
        assertAll(
            () -> assertEquals(2, vo.getTotalSamples()),
            () -> assertEquals(1, vo.getMaturedSamples()),
            () -> assertEquals(1, vo.getImmatureSamples()),
            () -> assertEquals(new BigDecimal("0.3000"), vo.getCollectionRecoveryRate()),
            () -> assertEquals(1, metrics.get("FPD7").getMaturedSamples()),
            () -> assertEquals(1, metrics.get("FPD7").getImmatureSamples()),
            () -> assertEquals(new BigDecimal("1.0000"), metrics.get("FPD7").getRate()),
            () -> assertEquals(new BigDecimal("1.0000"), metrics.get("FPD30").getRate()),
            () -> assertEquals(new BigDecimal("0.0000"), metrics.get("FPD60").getRate()),
            () -> assertEquals(new BigDecimal("1.0000"), metrics.get("OVERDUE").getRate()),
            () -> assertEquals(new BigDecimal("1.0000"), metrics.get("EVER_DPD").getRate()),
            () -> assertEquals(new BigDecimal("30.00"), metrics.get("EVER_DPD").getAverageValue()),
            () -> assertEquals(1, vo.getVersions().size()),
            () -> assertEquals("V2", version.getStrategyVersion()),
            () -> assertEquals("R1", version.getRuleArtifactHash()),
            () -> assertEquals("VS1", version.getVariableSetVersion()),
            () -> assertEquals("M1:2", version.getModelVersions()),
            () -> assertEquals(new BigDecimal("0.3000"), version.getCollectionRecoveryRate()),
            () -> assertEquals(1, vo.getVintage().size()),
            () -> assertEquals("2026-09", vo.getVintage().getFirst().getCohortMonth()),
            () -> assertEquals(3, vo.getVintage().getFirst().getMob()),
            () -> assertEquals(new BigDecimal("1.0000"), vo.getVintage().getFirst().getBadRate()),
            () -> assertEquals(1, vo.getMobMigration().size()),
            () -> assertEquals(3, vo.getMobMigration().getFirst().getMob()),
            () -> assertEquals(new BigDecimal("1.0000"), vo.getMobMigration().getFirst().getMigrationRate())
        );
    }

    private RiskDecision decision(Long id, Long productId, String strategyVersion, String ruleHash,
                                  String variableSetVersion, LocalDateTime decisionTime) {
        RiskDecision d = new RiskDecision();
        d.setDecisionId(id);
        d.setProductId(productId);
        d.setStrategyVersion(strategyVersion);
        d.setRuleArtifactHash(ruleHash);
        d.setVariableSetVersion(variableSetVersion);
        d.setDecisionTime(decisionTime);
        return d;
    }

    private RiskSample sample(Long id, Long decisionId, LocalDateTime start, LocalDateTime end) {
        RiskSample s = new RiskSample();
        s.setSampleId(id);
        s.setDecisionId(decisionId);
        s.setPerformanceStartTime(start);
        s.setPerformanceEndTime(end);
        return s;
    }

    private RiskSampleLabel label(Long sampleId, String code, int numeric, String value) {
        RiskSampleLabel label = new RiskSampleLabel();
        label.setSampleId(sampleId);
        label.setYCode(code);
        label.setLabelVersion(1);
        label.setLabelStatus("MATURE");
        label.setNumericValue(BigDecimal.valueOf(numeric));
        label.setLabelValue(value);
        return label;
    }
}
