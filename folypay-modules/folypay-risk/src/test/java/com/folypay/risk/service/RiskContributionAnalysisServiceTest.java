package com.folypay.risk.service;

import com.folypay.risk.config.properties.RiskOperationsProperties;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.RiskListHitFact;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.bo.ContributionAnalysisQueryBo;
import com.folypay.risk.domain.vo.ListContributionVo;
import com.folypay.risk.domain.vo.ModelContributionVo;
import com.folypay.risk.domain.vo.RiskContributionAnalysisVo;
import com.folypay.risk.domain.vo.RuleContributionVo;
import com.folypay.risk.domain.vo.VariableContributionVo;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskDecisionRuleHitMapper;
import com.folypay.risk.mapper.RiskListHitFactMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskContributionAnalysisServiceTest {

    @Mock
    private RiskDecisionMapper decisionMapper;
    @Mock
    private RiskDecisionRuleHitMapper ruleHitMapper;
    @Mock
    private RiskDecisionModelMapper decisionModelMapper;
    @Mock
    private RiskListHitFactMapper listHitFactMapper;
    @Mock
    private RiskSampleMapper sampleMapper;
    @Mock
    private RiskSampleLabelMapper labelMapper;

    @Test
    void shouldAnalyzeRuleExclusiveRejectSubsequentBadRateOverlapAndModelVariableMetrics() {
        LocalDateTime from = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 12, 10, 0, 0);
        List<RiskDecision> decisions = new ArrayList<>(List.of(
            decision(1L, 1L, "V1", "REJECT", 101L, from.plusDays(1)),
            decision(2L, 1L, "V1", "REJECT", 102L, from.plusDays(2)),
            decision(3L, 1L, "V1", "PASS", 103L, from.plusDays(3)),
            decision(4L, 1L, "V1", "REJECT", 104L, from.plusDays(4)),
            decision(101L, 1L, "V1", "PASS", 900L, from.minusDays(5)),
            decision(102L, 1L, "V1", "PASS", 901L, from.minusDays(6)),
            decision(103L, 1L, "V1", "PASS", 902L, from.minusDays(7))));
        when(decisionMapper.selectList(any())).thenReturn(decisions);
        when(ruleHitMapper.selectList(any())).thenReturn(List.of(
            hit(1L, "R1", "规则1", "SET1", null), hit(1L, "R2", "规则2", "SET1", "MUTEX_A"),
            hit(2L, "R1", "规则1", "SET1", null), hit(2L, "R2", "规则2", "SET1", "MUTEX_A"),
            hit(3L, "R1", "规则1", "SET1", null),
            hit(4L, "R3", "规则3", "SET2", null)));
        when(sampleMapper.selectList(any())).thenReturn(List.of(
            sample(11L, 1L), sample(12L, 2L), sample(13L, 3L), sample(14L, 4L)));
        when(labelMapper.selectList(any())).thenReturn(List.of(
            label(11L, 1, "BAD"), label(12L, 0, "GOOD"), label(13L, 0, "GOOD"), label(14L, 1, "BAD")));
        when(listHitFactMapper.selectList(any())).thenReturn(List.of(
            listFact(1L, "BLACKLIST", "INTERNAL", 1L, 101L, "ACTIVE", "QUERY", from.plusDays(1)),
            listFact(2L, "BLACKLIST", "INTERNAL", 1L, 999L, "RESOLVED", "OVERDUE", from.plusDays(2))));

        List<RiskDecisionModel> modelCalls = new ArrayList<>();
        modelCalls.add(model(101L, "M1", "v1", "600", "0.5",
            "[{\"variableCode\":\"V_BASE\",\"contribution\":1.0,\"missing\":false}]"));
        modelCalls.add(model(102L, "M1", "v1", "450", "0.4",
            "[{\"variableCode\":\"V_BASE\",\"contribution\":1.0,\"missing\":false}]"));
        modelCalls.add(model(103L, "M1", "v1", "300", "0.3",
            "[{\"variableCode\":\"V_BASE\",\"contribution\":1.0,\"missing\":false}]"));
        modelCalls.add(model(1L, "M1", "v1", "800", "0.8",
            "[{\"variableCode\":\"V_A\",\"contribution\":3.0,\"missing\":false},{\"variableCode\":\"V_B\",\"contribution\":-1.0,\"missing\":true}]"));
        modelCalls.add(model(2L, "M1", "v1", "400", "0.2",
            "[{\"variableCode\":\"V_A\",\"contribution\":1.0,\"missing\":false}]"));
        modelCalls.add(model(3L, "M1", "v1", "300", "0.1",
            "[{\"variableCode\":\"V_A\",\"contribution\":-2.0,\"missing\":false}]"));
        modelCalls.add(model(4L, "M1", "v1", "650", "0.9",
            "[{\"variableCode\":\"V_A\",\"contribution\":1.0,\"missing\":false}]"));
        when(decisionModelMapper.selectList(any())).thenReturn(modelCalls);

        RiskContributionAnalysisService service = new RiskContributionAnalysisService(decisionMapper, ruleHitMapper,
            decisionModelMapper, listHitFactMapper, sampleMapper, labelMapper, JsonMapper.builder().build(),
            new RiskOperationsProperties());
        ContributionAnalysisQueryBo query = new ContributionAnalysisQueryBo();
        query.setFromDecisionTime(from);
        query.setToDecisionTime(to);
        query.setAsOfTime(LocalDateTime.of(2026, 12, 26, 0, 0));
        query.setProductId(1L);
        RiskContributionAnalysisVo vo = service.analyze(query);

        Map<String, RuleContributionVo> rules = vo.getRules().stream()
            .collect(Collectors.toMap(RuleContributionVo::getRuleCode, Function.identity()));
        ListContributionVo list = vo.getLists().getFirst();
        ModelContributionVo model = vo.getModels().getFirst();
        Map<String, VariableContributionVo> variables = vo.getVariables().stream()
            .collect(Collectors.toMap(VariableContributionVo::getVariableCode, Function.identity()));

        assertAll(
            () -> assertEquals(4, vo.getDecisionCount()),
            () -> assertEquals(3, rules.get("R1").getHitCount()),
            () -> assertEquals(new BigDecimal("0.7500"), rules.get("R1").getHitRate()),
            () -> assertEquals(0, rules.get("R1").getExclusiveRejectCount()),
            () -> assertEquals(1, rules.get("R3").getExclusiveRejectCount()),
            () -> assertEquals(new BigDecimal("0.3333"), rules.get("R3").getRejectContributionRate()),
            () -> assertEquals(new BigDecimal("1.0000"), rules.get("R3").getSubsequentBadRate()),
            () -> assertEquals(new BigDecimal("0.3333"), rules.get("R1").getSubsequentBadRate()),
            () -> assertEquals(2, rules.get("R2").getOverlapCount()),
            () -> assertTrue(rules.get("R2").isRedundantFlag()),
            () -> assertTrue(rules.get("R2").getConflictHint().contains("冗余")),
            () -> assertTrue(vo.getConflictHints().stream().anyMatch(hint -> hint.contains("R2"))),
            () -> assertEquals("BLACKLIST", list.getSubjectType()),
            () -> assertEquals(2, list.getHitCount()),
            () -> assertEquals(1, list.getActiveHitCount()),
            () -> assertEquals(2, list.getDistinctSubjects()),
            () -> assertEquals(1L, list.getHitTypeDistribution().get("QUERY")),
            () -> assertEquals(new BigDecimal("1.0000"), list.getSubsequentBadRate()),
            () -> assertEquals(4, model.getCallCount()),
            () -> assertNotNull(model.getScorePsi()),
            () -> assertTrue(model.getScorePsi().compareTo(BigDecimal.ZERO) > 0),
            () -> assertEquals(new BigDecimal("1.000000"), model.getKs()),
            () -> assertEquals(new BigDecimal("1.000000"), model.getAuc()),
            () -> assertEquals(new BigDecimal("0.000000"), model.getCalibrationError()),
            () -> assertEquals(4, model.getMatureSampleCount()),
            () -> assertEquals(new BigDecimal("0.500000"), model.getBadRate()),
            () -> assertEquals(new BigDecimal("0.250000"), model.getMissingRate()),
            () -> assertEquals(4, variables.get("V_A").getSampleCount()),
            () -> assertEquals(new BigDecimal("3.000000"), variables.get("V_A").getTotalContribution()),
            () -> assertEquals(new BigDecimal("0.750000"), variables.get("V_A").getAvgContribution()),
            () -> assertEquals(new BigDecimal("1.0000"), variables.get("V_B").getMissingRate())
        );
    }

    private RiskDecision decision(Long id, Long productId, String strategyVersion, String result,
                                  Long customerId, LocalDateTime time) {
        RiskDecision d = new RiskDecision();
        d.setDecisionId(id);
        d.setProductId(productId);
        d.setStrategyVersion(strategyVersion);
        d.setRiskResult(result);
        d.setCustomerId(customerId);
        d.setDecisionTime(time);
        return d;
    }

    private RiskDecisionRuleHit hit(Long decisionId, String code, String name, String ruleSet, String mutexGroup) {
        RiskDecisionRuleHit hit = new RiskDecisionRuleHit();
        hit.setDecisionId(decisionId);
        hit.setRuleCode(code);
        hit.setRuleName(name);
        hit.setRuleSetCode(ruleSet);
        hit.setMutexGroup(mutexGroup);
        hit.setHitFlag("Y");
        return hit;
    }

    private RiskSample sample(Long sampleId, Long decisionId) {
        RiskSample sample = new RiskSample();
        sample.setSampleId(sampleId);
        sample.setDecisionId(decisionId);
        sample.setPerformanceStartTime(LocalDateTime.of(2026, 10, 1, 0, 0));
        return sample;
    }

    private RiskSampleLabel label(Long sampleId, int numeric, String type) {
        RiskSampleLabel label = new RiskSampleLabel();
        label.setSampleId(sampleId);
        label.setLabelVersion(1);
        label.setLabelStatus("MATURE");
        label.setLabelType(type);
        label.setNumericValue(BigDecimal.valueOf(numeric));
        return label;
    }

    private RiskListHitFact listFact(Long id, String subjectType, String sourceType, Long productId,
                                     Long subjectId, String status, String hitType, LocalDateTime time) {
        RiskListHitFact fact = new RiskListHitFact();
        fact.setHitFactId(id);
        fact.setSubjectType(subjectType);
        fact.setSubjectHash("H" + id);
        fact.setSourceType(sourceType);
        fact.setProductId(productId);
        fact.setSubjectId(subjectId);
        fact.setHitStatus(status);
        fact.setHitType(hitType);
        fact.setHitTime(time);
        return fact;
    }

    private RiskDecisionModel model(Long decisionId, String code, String version, String score,
                                    String predictedProbability, String contributions) {
        RiskDecisionModel model = new RiskDecisionModel();
        model.setDecisionId(decisionId);
        model.setModelCode(code);
        model.setModelVersion(version);
        model.setScore(new BigDecimal(score));
        model.setOutputData("{\"predictedBadProbability\":" + predictedProbability + "}");
        model.setContributionJson(contributions);
        model.setModelStatus("SUCCESS");
        return model;
    }
}
