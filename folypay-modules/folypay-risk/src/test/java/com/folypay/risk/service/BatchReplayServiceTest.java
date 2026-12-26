package com.folypay.risk.service;

import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import com.folypay.risk.config.properties.RiskOperationsProperties;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.bo.BatchReplayQueryBo;
import com.folypay.risk.domain.vo.BatchReplayDiffSampleVo;
import com.folypay.risk.domain.vo.BatchReplayReportVo;
import com.folypay.risk.domain.vo.DecisionReplayReportVo;
import com.folypay.risk.mapper.RiskDecisionMapper;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BatchReplayServiceTest {

    @Mock
    private RiskDecisionMapper decisionMapper;
    @Mock
    private DecisionReplayService replayService;
    @Mock
    private RiskSampleMapper sampleMapper;
    @Mock
    private RiskSampleLabelMapper labelMapper;

    @Test
    void shouldReplayHistoricalBatchIsolatedWithCandidateAndDiffFields() {
        LocalDateTime from = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 12, 10, 0, 0);
        when(decisionMapper.selectList(any())).thenReturn(List.of(
            decision(1L, 1L, from.plusDays(1)),
            decision(2L, 1L, from.plusDays(2)),
            decision(3L, 2L, from.plusDays(1))));
        when(sampleMapper.selectList(any())).thenReturn(List.of(
            sample(11L, 1L, LocalDateTime.of(2026, 10, 1, 0, 0)),
            sample(12L, 2L, LocalDateTime.now().minusDays(1))));
        when(labelMapper.selectList(any())).thenReturn(List.of(
            label(11L, "MATURE", 1),
            label(12L, "OBSERVING", 0)));
        when(replayService.replayCandidate(eq(1L), eq("V2"), eq("{\"candidate\":true}"), any()))
            .thenReturn(report(1L, "PASS", "PASS", suggestion("10000", 12, "0.10"),
                suggestion("12000", 12, "0.12"), List.of("R1"), List.of("R1", "R2"),
                List.of("SUGGESTION_DIFFERENT")));
        when(replayService.replayCandidate(eq(2L), eq("V2"), eq("{\"candidate\":true}"), any()))
            .thenReturn(report(2L, "REJECT", "PASS", null, suggestion("5000", 6, "0.08"),
                List.of("REJECT"), List.of("PASS"), List.of("DECISION_RESULT_DIFFERENT")));

        BatchReplayQueryBo query = new BatchReplayQueryBo();
        query.setFromDecisionTime(from);
        query.setToDecisionTime(to);
        query.setProductId(1L);
        query.setCandidateStrategyVersion("V2");
        query.setCandidateStrategyDefinitionJson("{\"candidate\":true}");
        query.setCandidateModelCode("M1");
        query.setCandidateModelVersion("v2");
        query.setCandidateModelType("SCORECARD");
        query.setCandidateModelConfigJson("{\"model\":\"candidate\"}");
        query.setCandidateModelEngineVersion("ENGINE-1");
        BatchReplayService service = new BatchReplayService(decisionMapper, replayService, sampleMapper,
            labelMapper, new RiskOperationsProperties());

        BatchReplayReportVo vo = service.replay(query);

        Map<Long, BatchReplayDiffSampleVo> samples = vo.getDiffSamples().stream()
            .collect(Collectors.toMap(BatchReplayDiffSampleVo::getDecisionId, Function.identity()));
        assertAll(
            () -> assertEquals("ISOLATED_HISTORICAL", vo.getReplayMode()),
            () -> assertFalse(vo.isExternalDataQueried()),
            () -> assertFalse(vo.isProductionAffected()),
            () -> assertEquals(2, vo.getTotalCount()),
            () -> assertEquals(0, vo.getConsistentCount()),
            () -> assertEquals(2, vo.getDiffCount()),
            () -> assertEquals(new BigDecimal("0.5000"), vo.getOriginalPassRate()),
            () -> assertEquals(new BigDecimal("1.0000"), vo.getReplayedPassRate()),
            () -> assertEquals(1, vo.getPostloanMatureCount()),
            () -> assertEquals(1, vo.getPostloanBadCount()),
            () -> assertEquals(new BigDecimal("1.0000"), vo.getPostloanBadRate()),
            () -> assertEquals("V2", vo.getCandidateStrategyVersion()),
            () -> assertEquals("v2", vo.getCandidateModelVersion()),
            () -> assertEquals(2, samples.size()),
            () -> assertFalse(samples.get(1L).isResultChanged()),
            () -> assertEquals(new BigDecimal("2000.000000"), samples.get(1L).getAmountDiff()),
            () -> assertEquals(new BigDecimal("0.020000"), samples.get(1L).getRateDiff()),
            () -> assertEquals(0, samples.get(1L).getTermDiff()),
            () -> assertTrue(samples.get(1L).isReasonCodeChanged()),
            () -> assertEquals(List.of("R1"), samples.get(1L).getOriginalReasonCodes()),
            () -> assertEquals(List.of("R1", "R2"), samples.get(1L).getReplayedReasonCodes()),
            () -> assertEquals("BAD", samples.get(1L).getPostloanStatus()),
            () -> assertEquals(Boolean.TRUE, samples.get(1L).getPostloanBad()),
            () -> assertTrue(samples.get(2L).isResultChanged()),
            () -> assertNull(samples.get(2L).getOriginalAmount()),
            () -> assertEquals(new BigDecimal("5000"), samples.get(2L).getReplayedAmount()),
            () -> assertTrue(samples.get(2L).isReasonCodeChanged()),
            () -> assertEquals("IMMATURE", samples.get(2L).getPostloanStatus()),
            () -> assertNull(samples.get(2L).getPostloanBad()),
            () -> verify(replayService, times(2)).replayCandidate(any(), eq("V2"),
                eq("{\"candidate\":true}"), eq(new DecisionReplayService.CandidateModelReplay("M1", "v2",
                    "SCORECARD", "{\"model\":\"candidate\"}", "ENGINE-1"))),
            () -> verify(decisionMapper).selectList(any()),
            () -> verifyNoMoreInteractions(decisionMapper, sampleMapper, labelMapper)
        );
    }

    @Test
    void shouldRejectCandidateStrategyWithoutDefinition() {
        BatchReplayService service = new BatchReplayService(decisionMapper, replayService, sampleMapper,
            labelMapper, new RiskOperationsProperties());
        BatchReplayQueryBo query = new BatchReplayQueryBo();
        query.setCandidateStrategyVersion("V2");
        assertThrows(com.folypay.common.core.exception.ServiceException.class, () -> service.replay(query));
    }

    private RiskDecision decision(Long id, Long productId, LocalDateTime time) {
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(id);
        decision.setProductId(productId);
        decision.setDecisionTime(time);
        return decision;
    }

    private RiskSample sample(Long id, Long decisionId, LocalDateTime performanceStart) {
        RiskSample sample = new RiskSample();
        sample.setSampleId(id);
        sample.setDecisionId(decisionId);
        sample.setPerformanceStartTime(performanceStart);
        return sample;
    }

    private RiskSampleLabel label(Long sampleId, String status, int numeric) {
        RiskSampleLabel label = new RiskSampleLabel();
        label.setSampleId(sampleId);
        label.setLabelVersion(1);
        label.setLabelStatus(status);
        label.setLabelType(numeric > 0 ? "BAD" : "GOOD");
        label.setNumericValue(BigDecimal.valueOf(numeric));
        return label;
    }

    private RemoteRiskSuggestion suggestion(String amount, int term, String rate) {
        RemoteRiskSuggestion suggestion = new RemoteRiskSuggestion();
        suggestion.setAmount(new BigDecimal(amount));
        suggestion.setTerm(term);
        suggestion.setRate(new BigDecimal(rate));
        return suggestion;
    }

    private DecisionReplayReportVo report(Long decisionId, String original, String replayed,
                                          RemoteRiskSuggestion originalSuggestion,
                                          RemoteRiskSuggestion replayedSuggestion,
                                          List<String> originalReasons, List<String> replayedReasons,
                                          List<String> differences) {
        return new DecisionReplayReportVo(decisionId, "DIFFERENT", false, original, original, replayed,
            new BigDecimal("700"), new BigDecimal("720"), "V1", "hash", List.of("POLICY"), List.of(),
            differences, List.of(), List.of(), originalSuggestion, replayedSuggestion, null, null,
            originalReasons, replayedReasons);
    }
}
