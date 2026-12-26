package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.model.ModelChallengerEvaluation;
import com.folypay.risk.core.model.ModelPerformanceObservation;
import com.folypay.risk.core.model.OnlineModelArtifact;
import com.folypay.risk.core.strategy.ExperimentPromotionGate;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.bo.RiskExperimentBo;
import com.folypay.risk.domain.vo.RiskExperimentVo;
import com.folypay.risk.mapper.RiskExperimentMapper;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("模型挑战者：稳定分流、成熟比较、晋级门禁、审批与退出回落")
class ModelChallengerServiceTest {

    private static final String PASS_GATE = """
        {"minMatureSamples": 2, "metrics": {
          "challengerBadRate": {"max": 0.40},
          "aucDelta": {"min": -0.10},
          "challengerKs": {"min": 0.50},
          "challengerMatureSamples": {"min": 2}
        }}
        """;

    private final RiskExperimentMapper experimentMapper = mock(RiskExperimentMapper.class);
    private final RiskModelMapper modelMapper = mock(RiskModelMapper.class);
    private final RiskModelVersionMapper versionMapper = mock(RiskModelVersionMapper.class);
    private final IRiskModelVersionService versionService = mock(IRiskModelVersionService.class);
    private final ModelObservationCollector observationCollector = mock(ModelObservationCollector.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final ModelChallengerService service = new ModelChallengerService(experimentMapper, modelMapper,
        versionMapper, versionService, observationCollector, new ExperimentPromotionGate(jsonMapper), jsonMapper);
    private final LocalDateTime startTime = LocalDateTime.of(2026, 11, 1, 0, 0);
    private final LocalDateTime evaluationTime = LocalDateTime.of(2026, 11, 20, 0, 0);
    private RiskExperiment experiment;
    private RiskModel model;
    private RiskModelVersion championVersion;
    private RiskModelVersion challengerVersion;

    @BeforeEach
    void setUp() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
        experiment = experiment();
        model = new RiskModel();
        model.setModelId(10L);
        model.setModelCode("APP_SCORE");
        model.setSceneCode("CREDIT");
        model.setModelStatus("DEPLOYED");
        model.setChampionVersionId(1001L);
        model.setCurrentVersion("V1");
        championVersion = version(1001L, "V1", "DEPLOYED");
        challengerVersion = version(1002L, "V2", "APPROVED");
        lenient().when(experimentMapper.selectById(500L)).thenReturn(experiment);
        lenient().when(experimentMapper.updateById(any(RiskExperiment.class))).thenReturn(1);
        lenient().when(modelMapper.selectById(10L)).thenReturn(model);
        lenient().when(modelMapper.updateById(any(RiskModel.class))).thenReturn(1);
        lenient().when(versionMapper.selectById(1001L)).thenReturn(championVersion);
        lenient().when(versionMapper.selectById(1002L)).thenReturn(challengerVersion);
        lenient().when(versionMapper.updateById(any(RiskModelVersion.class))).thenReturn(1);
        lenient().when(versionService.loadOnline(1001L)).thenReturn(mock(OnlineModelArtifact.class));
        lenient().when(versionService.loadOnline(1002L)).thenReturn(mock(OnlineModelArtifact.class));
    }

    @Test
    @DisplayName("同组稳定哈希分流并按产品、渠道、客群范围限定，未运行或范围不符回落冠军")
    void shouldRouteStablyWithinScope() {
        experiment.setProductId(7L);
        experiment.setChannel("APP");
        experiment.setCustomerGroup("NEW");
        when(experimentMapper.selectRunningModelByChampionVersion(eq(1001L), any(LocalDateTime.class)))
            .thenReturn(experiment);

        Set<Long> sameKey = new TreeSet<>();
        long challengerHits = 0;
        for (int key = 1; key <= 1000; key++) {
            Long routed = service.routeVersion(1001L, key, 7L, "APP", "NEW", startTime.plusDays(1));
            if (key <= 20) {
                sameKey.add(routed);
                assertEquals(routed, service.routeVersion(1001L, key, 7L, "APP", "NEW", startTime.plusDays(1)));
            }
            if (1002L == routed) {
                challengerHits++;
            }
        }
        long finalChallengerHits = challengerHits;
        assertAll(
            () -> assertEquals(Set.of(1001L, 1002L), sameKey),
            () -> assertTrue(finalChallengerHits >= 120 && finalChallengerHits <= 280,
                () -> "20%流量实际命中=" + finalChallengerHits),
            () -> assertEquals(1001L, service.routeVersion(1001L, "K1", 99L, "APP", "NEW",
                startTime.plusDays(1))),
            () -> assertEquals(1001L, service.routeVersion(1001L, "K1", 7L, "WEB", "NEW",
                startTime.plusDays(1))),
            () -> assertEquals(1001L, service.routeVersion(1001L, "K1", 7L, "APP", null,
                startTime.plusDays(1))),
            () -> assertEquals(9999L, service.routeVersion(9999L, "K1", 7L, "APP", "NEW",
                startTime.plusDays(1)))
        );
    }

    @Test
    @DisplayName("汇总冠军与挑战者成熟表现并执行晋级门禁，未达标且观察期结束自动暂停回落")
    void shouldCompareMaturePerformanceAndApplyPromotionGate() {
        when(observationCollector.collect(eq(1001L), any(), any())).thenReturn(championObservations());
        when(observationCollector.collect(eq(1002L), any(), any())).thenReturn(passChallengerObservations());

        ModelChallengerEvaluation evaluation = service.recordEvaluation(500L, evaluationTime);

        assertAll(
            () -> assertTrue(evaluation.passed()),
            () -> assertEquals(4, evaluation.champion().callCount()),
            () -> assertEquals(4, evaluation.champion().matureCount()),
            () -> assertEquals(0, new BigDecimal("0.500000").compareTo(evaluation.champion().badRate())),
            () -> assertEquals(0, new BigDecimal("0.250000").compareTo(evaluation.challenger().badRate())),
            () -> assertEquals(0, new BigDecimal("-0.25").compareTo(evaluation.metrics().get("badRateDelta"))),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(evaluation.metrics().get("challengerAuc"))),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(evaluation.metrics().get("challengerKs"))),
            () -> assertEquals(8L, experiment.getSampleCount()),
            () -> assertEquals(8L, experiment.getMatureSampleCount()),
            () -> assertTrue(experiment.getResultSummary().contains("\"passed\":true")),
            () -> assertTrue(experiment.getResultSummary().contains("challenger")),
            () -> assertEquals("RUNNING", experiment.getExperimentStatus())
        );

        experiment.setExperimentStatus("RUNNING");
        experiment.setMetricDefinitionJson(PASS_GATE.replace("0.40", "0.10"));
        ModelChallengerEvaluation failed = service.recordEvaluation(500L, evaluationTime);

        assertAll(
            () -> assertFalse(failed.passed()),
            () -> assertTrue(failed.reasons().stream().anyMatch(reason -> reason.contains("challengerBadRate"))),
            () -> assertEquals("PAUSED", experiment.getExperimentStatus()),
            () -> assertTrue(experiment.getRemark().contains("回落冠军"))
        );
    }

    @Test
    @DisplayName("晋级申请与审批替换冠军，退出实验恢复原冠军并保留完整历史证据")
    void shouldPromoteThenExitAndRestoreChampionWithEvidence() {
        when(observationCollector.collect(eq(1001L), any(), any())).thenReturn(championObservations());
        when(observationCollector.collect(eq(1002L), any(), any())).thenReturn(passChallengerObservations());

        RiskExperimentVo requested = service.requestPromotion(500L, evaluationTime);
        RiskExperimentVo promoted = service.approvePromotion(500L, "risk-head", "挑战者表现优于冠军", evaluationTime);

        assertAll(
            () -> assertEquals("PENDING_APPROVAL", requested.getExperimentStatus()),
            () -> assertEquals("PROMOTED", promoted.getExperimentStatus()),
            () -> assertEquals("risk-head", experiment.getPromotionApprover()),
            () -> assertEquals("挑战者表现优于冠军", experiment.getPromotionOpinion()),
            () -> assertEquals(1002L, model.getChampionVersionId()),
            () -> assertEquals("V2", model.getCurrentVersion()),
            () -> assertEquals("DEPLOYED", challengerVersion.getVersionStatus()),
            () -> assertEquals("STANDBY", championVersion.getVersionStatus()),
            () -> assertTrue(experiment.getResultSummary().contains("promotion")),
            () -> assertTrue(experiment.getResultSummary().contains("previousChampionVersionId"))
        );
        String promotedSummary = experiment.getResultSummary();
        model.setChampionVersionId(1002L);
        model.setCurrentVersion("V2");
        challengerVersion.setVersionStatus("DEPLOYED");

        RiskExperimentVo exited = service.exit(500L, "risk-head", "挑战者近期表现恶化，回退冠军", evaluationTime.plusDays(1));

        assertAll(
            () -> assertEquals("TERMINATED", exited.getExperimentStatus()),
            () -> assertEquals(1001L, model.getChampionVersionId()),
            () -> assertEquals("V1", model.getCurrentVersion()),
            () -> assertEquals("DEPLOYED", championVersion.getVersionStatus()),
            () -> assertEquals("STANDBY", challengerVersion.getVersionStatus()),
            () -> assertTrue(experiment.getResultSummary().contains("exit")),
            () -> assertTrue(experiment.getResultSummary().contains("restoredChampionVersionId")),
            () -> assertTrue(experiment.getResultSummary().contains("previousSummary")),
            () -> assertTrue(experiment.getResultSummary().contains("promotion")),
            () -> assertTrue(experiment.getRemark().contains("EXIT by risk-head"))
        );
    }

    @Test
    @DisplayName("创建实验校验模型冠军、版本归属、流量范围与晋级条件，启动后进入运行中")
    void shouldCreateAndStartModelExperiment() {
        when(experimentMapper.insert(any(RiskExperiment.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskExperiment.class).setExperimentId(600L);
            return 1;
        });
        RiskExperimentBo bo = new RiskExperimentBo();
        bo.setExperimentCode("MODEL-EXP-1");
        bo.setExperimentName("模型挑战者实验");
        bo.setSceneCode("CREDIT");
        bo.setChampionId(10L);
        bo.setChallengerId(10L);
        bo.setChampionVersionId(1001L);
        bo.setChallengerVersionId(1002L);
        bo.setTrafficRate(new BigDecimal("20"));
        bo.setStartTime(startTime);
        bo.setObservationDays(1);
        bo.setMetricDefinitionJson(PASS_GATE);

        RiskExperimentVo created = service.createExperiment(bo);
        RiskExperiment saved = new RiskExperiment();
        saved.setExperimentId(600L);
        saved.setSubjectType("MODEL");
        saved.setExperimentStatus("DRAFT");
        saved.setExperimentCode("MODEL-EXP-1");
        saved.setChampionId(10L);
        saved.setChallengerId(10L);
        saved.setChampionVersionId(1001L);
        saved.setChallengerVersionId(1002L);
        saved.setStartTime(startTime);
        saved.setObservationDays(1);
        saved.setMetricDefinitionJson(PASS_GATE);
        when(experimentMapper.selectById(600L)).thenReturn(saved);
        RiskExperimentVo started = service.start(600L, startTime);

        RiskExperimentBo invalid = new RiskExperimentBo();
        invalid.setExperimentCode("BAD");
        invalid.setExperimentName("BAD");
        invalid.setSceneCode("CREDIT");
        invalid.setChampionId(10L);
        invalid.setChallengerId(10L);
        invalid.setChampionVersionId(1002L);
        invalid.setChallengerVersionId(1001L);
        invalid.setTrafficRate(BigDecimal.ZERO);
        invalid.setStartTime(startTime);
        invalid.setObservationDays(1);
        invalid.setMetricDefinitionJson(PASS_GATE);

        assertAll(
            () -> assertEquals(600L, created.getExperimentId()),
            () -> assertEquals("DRAFT", created.getExperimentStatus()),
            () -> assertEquals("RUNNING", started.getExperimentStatus()),
            () -> assertThrows(ServiceException.class, () -> service.createExperiment(invalid)),
            () -> verify(experimentMapper, times(1)).insert(any(RiskExperiment.class))
        );
    }

    private RiskExperiment experiment() {
        RiskExperiment value = new RiskExperiment();
        value.setExperimentId(500L);
        value.setExperimentCode("MODEL-EXP-1");
        value.setExperimentName("模型挑战者实验");
        value.setSubjectType("MODEL");
        value.setSceneCode("CREDIT");
        value.setChampionId(10L);
        value.setChallengerId(10L);
        value.setChampionVersionId(1001L);
        value.setChallengerVersionId(1002L);
        value.setTrafficRate(new BigDecimal("20"));
        value.setStartTime(startTime);
        value.setObservationDays(1);
        value.setMetricDefinitionJson(PASS_GATE);
        value.setExperimentStatus("RUNNING");
        value.setSampleCount(0L);
        value.setMatureSampleCount(0L);
        value.setResultSummary("");
        return value;
    }

    private RiskModelVersion version(Long versionId, String versionNo, String status) {
        RiskModelVersion version = new RiskModelVersion();
        version.setModelVersionId(versionId);
        version.setModelId(10L);
        version.setVersionNo(versionNo);
        version.setVersionStatus(status);
        version.setApprovalStatus("APPROVED");
        version.setApprovedBy(99L);
        version.setApprovedTime(startTime.minusDays(10));
        return version;
    }

    private List<ModelPerformanceObservation> championObservations() {
        return List.of(observation("0.10", "MATURE", "GOOD"), observation("0.20", "MATURE", "GOOD"),
            observation("0.80", "MATURE", "BAD"), observation("0.90", "MATURE", "BAD"));
    }

    private List<ModelPerformanceObservation> passChallengerObservations() {
        return List.of(observation("0.10", "MATURE", "GOOD"), observation("0.20", "MATURE", "GOOD"),
            observation("0.30", "MATURE", "GOOD"), observation("0.90", "MATURE", "BAD"));
    }

    private ModelPerformanceObservation observation(String score, String status, String type) {
        return new ModelPerformanceObservation(new BigDecimal(score), null, status, type, false, false);
    }
}
