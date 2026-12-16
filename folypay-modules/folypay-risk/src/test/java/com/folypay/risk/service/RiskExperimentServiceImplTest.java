package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.strategy.ExperimentEvaluationResult;
import com.folypay.risk.core.strategy.ExperimentPromotionGate;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.bo.RiskExperimentEvaluationBo;
import com.folypay.risk.domain.vo.RiskExperimentVo;
import com.folypay.risk.mapper.RiskExperimentMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.impl.RiskExperimentServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("风险策略实验观察期与人工审批晋级")
class RiskExperimentServiceImplTest {

    private RiskExperimentMapper experimentMapper;
    private RiskStrategyMapper strategyMapper;
    private RiskStrategyVersionMapper versionMapper;
    private IRiskStrategyReleaseService releaseService;
    private RiskExperimentServiceImpl service;

    @BeforeAll
    static void initializeUtilities() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.getBeanFactory().registerSingleton("jsonMapper", JsonMapper.builder().build());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @BeforeEach
    void setUp() {
        experimentMapper = mock(RiskExperimentMapper.class);
        strategyMapper = mock(RiskStrategyMapper.class);
        versionMapper = mock(RiskStrategyVersionMapper.class);
        IRiskStrategyVersionService versionService = mock(IRiskStrategyVersionService.class);
        releaseService = mock(IRiskStrategyReleaseService.class);
        service = new RiskExperimentServiceImpl(experimentMapper, strategyMapper, versionMapper, versionService,
            releaseService, new ExperimentPromotionGate(), new StrategyReleaseSelector());
        when(experimentMapper.updateById(any(RiskExperiment.class))).thenReturn(1);
        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(1L);
        strategy.setSceneCode("CREDIT");
        strategy.setCurrentVersion("V1");
        strategy.setCurrentReleaseId(10L);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        RiskStrategyVersion champion = new RiskStrategyVersion();
        champion.setStrategyVersionId(1L);
        champion.setStrategyId(1L);
        champion.setVersionNo("V1");
        when(versionMapper.selectById(1L)).thenReturn(champion);
    }

    @Test
    @DisplayName("满足条件只生成申请，授权审批后才通过新发布晋级")
    void shouldNotPromoteWithoutExplicitApproval() {
        RiskExperiment experiment = experiment(LocalDateTime.now().minusDays(2), 1);
        when(experimentMapper.selectById(100L)).thenReturn(experiment);

        ExperimentEvaluationResult evaluation = service.recordEvaluation(100L, evaluation());
        assertTrue(evaluation.passed());
        assertEquals("RUNNING", experiment.getExperimentStatus());
        verify(releaseService, never()).promoteChallenger(any(), any(), any());

        RiskExperimentVo pending = service.requestPromotion(100L);
        assertEquals("PENDING_APPROVAL", pending.getExperimentStatus());
        verify(releaseService, never()).promoteChallenger(any(), any(), any());

        RiskExperimentVo promoted = service.approvePromotion(100L, "risk-admin", "批准晋级");
        assertAll(
            () -> assertEquals("PROMOTED", promoted.getExperimentStatus()),
            () -> assertEquals("risk-admin", experiment.getPromotionApprover())
        );
        verify(releaseService).promoteChallenger(experiment, "risk-admin", "批准晋级");
    }

    @Test
    @DisplayName("观察期未结束不能生成晋级申请")
    void shouldRejectPromotionDuringObservation() {
        RiskExperiment experiment = experiment(LocalDateTime.now().minusHours(1), 1);
        when(experimentMapper.selectById(100L)).thenReturn(experiment);

        ExperimentEvaluationResult evaluation = service.recordEvaluation(100L, evaluation());

        assertAll(
            () -> assertFalse(evaluation.passed()),
            () -> assertThrows(ServiceException.class, () -> service.requestPromotion(100L)),
            () -> assertEquals("RUNNING", experiment.getExperimentStatus())
        );
        verify(releaseService, never()).promoteChallenger(any(), any(), any());
    }

    @Test
    @DisplayName("实验按范围、观察时点和稳定流量选择挑战者")
    void shouldRouteChallengerByScopeAndObservationWindow() {
        RiskExperiment experiment = experiment(LocalDateTime.now().minusDays(1), 7);
        experiment.setProductId(10L);
        experiment.setChannel("APP");
        experiment.setCustomerGroup("A");
        when(experimentMapper.selectById(100L)).thenReturn(experiment);
        StrategyRouteContext matched = new StrategyRouteContext("CREDIT", 10L, "APP", "A", "customer-1",
            LocalDateTime.now());

        boolean first = service.isChallenger(100L, matched);

        assertAll(
            () -> assertEquals(first, service.isChallenger(100L, matched)),
            () -> assertFalse(service.isChallenger(100L, new StrategyRouteContext("CREDIT", 11L, "APP", "A",
                "customer-1", LocalDateTime.now()))),
            () -> assertFalse(service.isChallenger(100L, new StrategyRouteContext("CREDIT", 10L, "APP", "A",
                "customer-1", experiment.getStartTime().minusSeconds(1))))
        );
        experiment.setExperimentStatus("PAUSED");
        assertFalse(service.isChallenger(100L, matched));
    }

    private RiskExperiment experiment(LocalDateTime startTime, int observationDays) {
        RiskExperiment experiment = new RiskExperiment();
        experiment.setExperimentId(100L);
        experiment.setExperimentCode("EXP-1");
        experiment.setExperimentName("冠军挑战者");
        experiment.setSubjectType("STRATEGY");
        experiment.setSceneCode("CREDIT");
        experiment.setChampionId(1L);
        experiment.setChampionVersionId(1L);
        experiment.setChallengerId(1L);
        experiment.setChallengerVersionId(2L);
        experiment.setTrafficRate(BigDecimal.TEN);
        experiment.setStartTime(startTime);
        experiment.setObservationDays(observationDays);
        experiment.setMetricDefinitionJson("{\"minMatureSamples\":5,\"metrics\":{\"badRate\":{\"max\":0.05}}}");
        experiment.setExperimentStatus("RUNNING");
        experiment.setSampleCount(0L);
        experiment.setMatureSampleCount(0L);
        return experiment;
    }

    private RiskExperimentEvaluationBo evaluation() {
        RiskExperimentEvaluationBo bo = new RiskExperimentEvaluationBo();
        bo.setSampleCount(20L);
        bo.setMatureSampleCount(10L);
        bo.setMetrics(Map.of("badRate", new BigDecimal("0.02")));
        return bo;
    }
}
