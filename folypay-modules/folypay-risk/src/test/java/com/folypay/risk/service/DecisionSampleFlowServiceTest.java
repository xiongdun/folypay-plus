package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.impl.RiskDecisionServiceImpl;
import com.folypay.risk.service.impl.RiskSampleLabelServiceImpl;
import io.github.linpeilie.Converter;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("决策样本自动回流：通过/拒绝/人工/补件、幂等与拒绝样本无表现标记")
class DecisionSampleFlowServiceTest {

    private final RiskSampleMapper sampleMapper = mock(RiskSampleMapper.class);
    private final RiskYDefMapper yDefMapper = mock(RiskYDefMapper.class);
    private final RiskSampleLabelMapper labelMapper = mock(RiskSampleLabelMapper.class);
    private final RiskSampleLabelServiceImpl labelService = new RiskSampleLabelServiceImpl(labelMapper, sampleMapper,
        yDefMapper);
    private final DecisionSampleFlowService flowService = new DecisionSampleFlowService(sampleMapper, yDefMapper,
        labelService);
    private final LocalDateTime decisionTime = LocalDateTime.of(2026, 11, 15, 10, 30);

    @BeforeAll
    static void initializeMyBatis() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), RiskDecision.class);
    }

    @BeforeEach
    void setUp() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
        RiskYDef yDef = new RiskYDef();
        yDef.setYDefId(30L);
        yDef.setYCode("SHORT_LOAN");
        yDef.setVersionNo("V1");
        yDef.setObservationDays(7);
        yDef.setPerformanceDays(90);
        yDef.setYStatus("PUBLISHED");
        when(yDefMapper.selectLatestPublished()).thenReturn(yDef);
        when(sampleMapper.insert(any(RiskSample.class))).thenReturn(1);
        when(labelMapper.insert(any(RiskSampleLabel.class))).thenReturn(1);
    }

    @Test
    @DisplayName("通过决策自动生成样本并关联版本与变量快照，初始化未成熟标签")
    void shouldGenerateSampleFromPassedDecision() {
        RiskDecision decision = decision(700L, RiskResult.PASS.getCode(), FinalFlag.Y, ProcessStatus.SUCCESS);

        RiskSample sample = flowService.generateFromDecision(decision);

        ArgumentCaptor<RiskSampleLabel> labelCaptor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(sampleMapper).insert(sample);
        verify(labelMapper).insert(labelCaptor.capture());
        RiskSampleLabel label = labelCaptor.getValue();
        assertAll(
            () -> assertEquals("DS-700-DECISION_PASS", sample.getSampleNo()),
            () -> assertEquals(700L, sample.getDecisionId()),
            () -> assertEquals(55L, sample.getCustomerId()),
            () -> assertEquals("DECISION_PASS", sample.getSampleType()),
            () -> assertEquals(decisionTime, sample.getObservationTime()),
            () -> assertEquals(decisionTime.minusDays(7), sample.getObservationStartTime()),
            () -> assertEquals(decisionTime.plusDays(90), sample.getPerformanceEndTime()),
            () -> assertEquals(20L, sample.getVariableSetId()),
            () -> assertEquals("VS1", sample.getVariableSetVersion()),
            () -> assertEquals("OFF-V1", sample.getOfflineDataVersion()),
            () -> assertEquals("memory://snapshot/700", sample.getSnapshotUri()),
            () -> assertEquals("h".repeat(64), sample.getSnapshotHash()),
            () -> assertEquals("N", sample.getRejectFlag()),
            () -> assertEquals("ACTIVE", sample.getSampleStatus()),
            () -> assertNull(sample.getLoanContractId()),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(sample.getSampleWeight())),
            () -> assertEquals("APP", sample.getChannel()),
            () -> assertEquals("NEW", sample.getCustomerGroup()),
            () -> assertTrue(sample.getRemark().contains("strategyVersion=SV1")),
            () -> assertEquals("IMMATURE", label.getLabelStatus()),
            () -> assertEquals("INDETERMINATE", label.getLabelType()),
            () -> assertEquals("N", label.getRejectInferenceFlag()),
            () -> assertEquals(sample.getSampleId(), label.getSampleId())
        );
    }

    @Test
    @DisplayName("重复回调按决策与样本类型幂等返回既有样本，不重复插入样本或标签")
    void shouldBeIdempotentForDuplicateCallback() {
        RiskSample existing = new RiskSample();
        existing.setSampleId(900L);
        existing.setDecisionId(701L);
        existing.setSampleType("DECISION_PASS");
        when(sampleMapper.selectByDecisionIdAndType(701L, "DECISION_PASS")).thenReturn(existing);

        RiskSample returned = flowService.generateFromDecision(
            decision(701L, RiskResult.PASS.getCode(), FinalFlag.Y, ProcessStatus.SUCCESS));

        assertAll(
            () -> assertSame(existing, returned),
            () -> verify(sampleMapper, never()).insert(any(RiskSample.class)),
            () -> verify(labelMapper, never()).insert(any(RiskSampleLabel.class))
        );
    }

    @Test
    @DisplayName("拒绝决策样本带拒绝标记、无借据无表现且标签不适用，不得伪造好客户标签")
    void shouldGenerateRejectedSampleWithoutPerformance() {
        RiskDecision decision = decision(702L, RiskResult.REJECT.getCode(), FinalFlag.Y, ProcessStatus.SUCCESS);

        RiskSample sample = flowService.generateFromDecision(decision);

        ArgumentCaptor<RiskSampleLabel> labelCaptor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(labelMapper).insert(labelCaptor.capture());
        RiskSampleLabel label = labelCaptor.getValue();
        assertAll(
            () -> assertEquals("DECISION_REJECT", sample.getSampleType()),
            () -> assertEquals("Y", sample.getRejectFlag()),
            () -> assertNull(sample.getLoanContractId()),
            () -> assertEquals("ACTIVE", sample.getSampleStatus()),
            () -> assertEquals("NOT_APPLICABLE", label.getLabelType()),
            () -> assertEquals("NOT_APPLICABLE", label.getLabelStatus()),
            () -> assertEquals("N", label.getRejectInferenceFlag())
        );
    }

    @Test
    @DisplayName("人工与补件决策分别回流独立样本类型且可共存，非有效决策不生成样本")
    void shouldGenerateManualAndSupplementSamplesAndSkipNonEffective() {
        RiskDecision manual = decision(703L, RiskResult.MANUAL.getCode(), FinalFlag.N, ProcessStatus.SUCCESS);
        RiskDecision supplement = decision(703L, RiskResult.SUPPLEMENT.getCode(), FinalFlag.N, ProcessStatus.SUCCESS);
        RiskDecision pending = decision(704L, "", FinalFlag.N, ProcessStatus.PROCESSING);

        RiskSample manualSample = flowService.generateFromDecision(manual);
        RiskSample supplementSample = flowService.generateFromDecision(supplement);
        RiskSample skipped = flowService.generateFromDecision(pending);

        assertAll(
            () -> assertEquals("DECISION_MANUAL", manualSample.getSampleType()),
            () -> assertEquals("DECISION_SUPPLEMENT", supplementSample.getSampleType()),
            () -> assertNotEquals(manualSample.getSampleId(), supplementSample.getSampleId()),
            () -> assertNull(skipped),
            () -> verify(sampleMapper, times(2)).insert(any(RiskSample.class))
        );
    }

    @Test
    @DisplayName("决策完成保存成功后自动触发样本回流，保存冲突不触发")
    void shouldTriggerSampleFlowAfterDecisionCompletion() {
        RiskDecisionMapper decisionMapper = mock(RiskDecisionMapper.class);
        DecisionSampleFlowService flow = mock(DecisionSampleFlowService.class);
        RiskDecisionServiceImpl decisionService = new RiskDecisionServiceImpl(decisionMapper);
        ReflectionTestUtils.setField(decisionService, "decisionSampleFlowService", flow);
        RiskDecision decision = decision(705L, RiskResult.PASS.getCode(), FinalFlag.Y, ProcessStatus.SUCCESS);
        when(decisionMapper.update(any(), any())).thenReturn(1, 0);

        boolean first = decisionService.completeAttempt(decision);
        boolean second = decisionService.completeAttempt(decision);

        assertAll(
            () -> assertTrue(first),
            () -> assertTrue(!second),
            () -> verify(flow, times(1)).generateFromDecision(decision),
            () -> assertNotNull(decision.getSnapshotHash())
        );
    }

    private RiskDecision decision(Long decisionId, String riskResult, FinalFlag finalFlag,
                                  ProcessStatus processStatus) {
        RiskDecision decision = new RiskDecision();
        decision.setDecisionId(decisionId);
        decision.setSceneCode("CREDIT");
        decision.setRequestId("REQ-" + decisionId);
        decision.setCustomerId(55L);
        decision.setBizType("CREDIT");
        decision.setBizId(88L);
        decision.setDecisionTime(decisionTime);
        decision.setEndTime(decisionTime.plusSeconds(1));
        decision.setRiskResult(riskResult);
        decision.setFinalFlag(finalFlag.getCode());
        decision.setProcessStatus(processStatus.getCode());
        decision.setVariableSetId(20L);
        decision.setVariableSetVersion("VS1");
        decision.setOfflineDataVersion("OFF-V1");
        decision.setSnapshotUri("memory://snapshot/" + decisionId);
        decision.setSnapshotHash("h".repeat(64));
        decision.setStrategyVersion("SV1");
        decision.setEngineVersion("ENGINE-1");
        decision.setChannel("APP");
        decision.setCustomerGroup("NEW");
        decision.setAttemptNo(1);
        return decision;
    }
}
