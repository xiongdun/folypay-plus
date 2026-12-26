package com.folypay.risk.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RejectReleaseBo;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskDecisionFeatureMapper;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskEventMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("拒绝申请抽样放行与低额挑战：审批、概率白名单、反例真实标签回流")
class RejectSamplingReleaseServiceTest {

    private final RiskDecisionMapper decisionMapper = mock(RiskDecisionMapper.class);
    private final RiskSampleMapper sampleMapper = mock(RiskSampleMapper.class);
    private final RiskSampleLabelMapper labelMapper = mock(RiskSampleLabelMapper.class);
    private final RiskYDefMapper yDefMapper = mock(RiskYDefMapper.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final RejectSamplingReleaseService service = new RejectSamplingReleaseService(decisionMapper,
        sampleMapper, labelMapper, yDefMapper, jsonMapper);

    private RiskDecision decision;
    private RiskYDef yDef;

    @BeforeEach
    void setUp() {
        decision = new RiskDecision();
        decision.setDecisionId(700L);
        decision.setCustomerId(55L);
        decision.setRiskResult(RiskResult.REJECT.getCode());
        decision.setSceneCode("CREDIT_INTAKE");
        decision.setChannel("APP");
        decision.setCustomerGroup("NEW");
        decision.setVariableSetId(20L);
        decision.setVariableSetVersion("VS1");
        decision.setOfflineDataVersion("OFF-V1");
        when(decisionMapper.selectById(700L)).thenReturn(decision);
        when(sampleMapper.insert(any(RiskSample.class))).thenReturn(1);
        when(labelMapper.insert(any(RiskSampleLabel.class))).thenReturn(1);
        yDef = new RiskYDef();
        yDef.setYDefId(30L);
        yDef.setYCode("SHORT_LOAN");
        yDef.setVersionNo("V1");
        yDef.setObservationDays(7);
        yDef.setPerformanceDays(30);
        yDef.setYStatus("PUBLISHED");
        when(yDefMapper.selectLatestPublished()).thenReturn(yDef);
    }

    @Test
    @DisplayName("批准比例放行拒绝申请，记录放行原因与抽样概率并初始化真实可观测样本")
    void shouldReleaseByApprovedSamplingRate() {
        RejectReleaseBo bo = releaseBo();
        bo.setSamplingRate(BigDecimal.ONE);

        RejectReleaseResult result = service.release(bo);

        ArgumentCaptor<RiskSample> sampleCaptor = ArgumentCaptor.forClass(RiskSample.class);
        ArgumentCaptor<RiskSampleLabel> labelCaptor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(sampleMapper).insert(sampleCaptor.capture());
        verify(labelMapper).insert(labelCaptor.capture());
        RiskSample sample = sampleCaptor.getValue();
        RiskSampleLabel label = labelCaptor.getValue();
        assertAll(
            () -> assertTrue(result.released()),
            () -> assertEquals("SAMPLING_RELEASE", result.reason()),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(result.samplingProbability())),
            () -> assertNotNull(result.sample()),
            () -> assertEquals("SAMPLING_RELEASE", sample.getSampleType()),
            () -> assertEquals("RR-700-SAMPLING_RELEASE", sample.getSampleNo()),
            () -> assertEquals("N", sample.getRejectFlag()),
            () -> assertNull(sample.getLoanContractId()),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(sample.getSampleWeight())),
            () -> assertTrue(sample.getRemark().contains("\"approvalNo\":\"APR-1\"")),
            () -> assertTrue(sample.getRemark().contains("\"releaseReason\":\"小流量放行获取反例\"")),
            () -> assertTrue(sample.getRemark().contains("\"samplingProbability\":1")),
            () -> assertEquals("IMMATURE", label.getLabelStatus()),
            () -> assertEquals("INDETERMINATE", label.getLabelType()),
            () -> assertEquals("N", label.getRejectInferenceFlag())
        );
    }

    @Test
    @DisplayName("白名单拒绝申请不受比例桶限制放行，低额挑战标记与金额上限留痕")
    void shouldReleaseWhitelistLowAmountChallenge() {
        RejectReleaseBo bo = releaseBo();
        bo.setSamplingRate(BigDecimal.ZERO);
        bo.setWhitelistDecisionIds(List.of(700L));
        bo.setLowAmountChallenge(true);
        bo.setLowAmountLimit(new BigDecimal("500"));

        RejectReleaseResult result = service.release(bo);

        assertAll(
            () -> assertTrue(result.released()),
            () -> assertEquals("LOW_AMOUNT_CHALLENGE", result.reason()),
            () -> assertEquals("CHALLENGE_RELEASE", result.sample().getSampleType()),
            () -> assertTrue(result.sample().getRemark().contains("\"lowAmountChallenge\":true")),
            () -> assertTrue(result.sample().getRemark().contains("\"lowAmountLimit\":500"))
        );
    }

    @Test
    @DisplayName("未命中抽样桶不放行且不生成样本")
    void shouldNotReleaseWhenBucketMissed() {
        long decisionId = findBucketMissDecisionId(100);
        decision.setDecisionId(decisionId);
        when(decisionMapper.selectById(decisionId)).thenReturn(decision);
        RejectReleaseBo bo = releaseBo();
        bo.setDecisionId(decisionId);
        bo.setSamplingRate(new BigDecimal("0.01"));

        RejectReleaseResult result = service.release(bo);

        assertAll(
            () -> assertFalse(result.released()),
            () -> assertEquals("SAMPLING_BUCKET_MISS", result.reason()),
            () -> assertNull(result.sample()),
            () -> verify(sampleMapper, never()).insert(any(RiskSample.class)),
            () -> verify(labelMapper, never()).insert(any(RiskSampleLabel.class))
        );
    }

    @Test
    @DisplayName("缺少审批、非拒绝决策或比例非法时拒绝放行")
    void shouldRejectUnapprovedOrInvalidRelease() {
        RejectReleaseBo missingApproval = releaseBo();
        missingApproval.setApprovedBy(null);
        RejectReleaseBo invalidRate = releaseBo();
        invalidRate.setSamplingRate(BigDecimal.ZERO);
        RiskDecision passed = new RiskDecision();
        passed.setDecisionId(701L);
        passed.setCustomerId(56L);
        passed.setRiskResult(RiskResult.PASS.getCode());
        when(decisionMapper.selectById(701L)).thenReturn(passed);
        RejectReleaseBo nonRejected = releaseBo();
        nonRejected.setDecisionId(701L);

        assertAll(
            () -> assertThrows(ServiceException.class, () -> service.release(missingApproval)),
            () -> assertThrows(ServiceException.class, () -> service.release(invalidRate)),
            () -> assertThrows(ServiceException.class, () -> service.release(nonRejected)),
            () -> verify(sampleMapper, never()).insert(any(RiskSample.class))
        );
    }

    @Test
    @DisplayName("放行样本按真实还款事件成熟真实标签，而非推断或伪造标签")
    void shouldProduceRealLabelForReleasedSample() {
        RejectReleaseBo bo = releaseBo();
        bo.setSamplingRate(BigDecimal.ONE);
        RejectReleaseResult result = service.release(bo);
        RiskSample released = result.sample();
        RiskSampleLabel initial = new RiskSampleLabel();
        initial.setLabelId(900L);
        initial.setSampleId(released.getSampleId());
        initial.setYDefId(30L);
        initial.setYCode("SHORT_LOAN");
        initial.setYVersion("V1");
        initial.setLabelVersion(1);
        initial.setLabelType("INDETERMINATE");
        initial.setLabelStatus("IMMATURE");
        initial.setLabelValue("");
        initial.setObservationTime(released.getObservationTime());
        initial.setPerformanceEndTime(released.getPerformanceEndTime());
        initial.setRejectInferenceFlag("N");
        released.setLoanContractId(88L);

        RiskSampleMapper calcSampleMapper = mock(RiskSampleMapper.class);
        RiskSampleLabelMapper calcLabelMapper = mock(RiskSampleLabelMapper.class);
        RiskYDefMapper calcYDefMapper = mock(RiskYDefMapper.class);
        RiskEventMapper eventMapper = mock(RiskEventMapper.class);
        RiskDecisionFeatureMapper featureMapper = mock(RiskDecisionFeatureMapper.class);
        when(calcSampleMapper.selectById(released.getSampleId())).thenReturn(released);
        when(calcSampleMapper.updateById(any(RiskSample.class))).thenReturn(1);
        when(calcLabelMapper.selectPendingCalculation(anyInt())).thenReturn(List.of(initial));
        when(calcLabelMapper.selectLatestBySampleAndYDef(released.getSampleId(), 30L)).thenReturn(initial);
        when(calcLabelMapper.insert(any(RiskSampleLabel.class))).thenReturn(1);
        when(calcYDefMapper.selectById(30L)).thenReturn(yDef);
        RiskDecisionFeature feature = new RiskDecisionFeature();
        feature.setFeatureId(1L);
        feature.setDecisionId(700L);
        feature.setAvailableTime(released.getObservationTime().minusDays(1));
        when(featureMapper.selectByDecisionId(700L)).thenReturn(List.of(feature));
        RiskEvent settled = new RiskEvent();
        settled.setEventRecordId(1L);
        settled.setEventId("EV-1");
        settled.setLoanContractId(88L);
        settled.setEventType("SETTLED");
        settled.setOccurredTime(released.getObservationTime().plusDays(10));
        when(eventMapper.selectByLoanContractUntil(eq(88L), any())).thenReturn(List.of(settled));
        RiskSampleLabelCalculationService calculationService = new RiskSampleLabelCalculationService(calcSampleMapper,
            calcLabelMapper, calcYDefMapper, eventMapper, featureMapper, jsonMapper);

        int changed = calculationService.calculateAndMature(released.getPerformanceEndTime().plusDays(1), 10);

        ArgumentCaptor<RiskSampleLabel> maturedCaptor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(calcLabelMapper).insert(maturedCaptor.capture());
        RiskSampleLabel matured = maturedCaptor.getValue();
        assertAll(
            () -> assertEquals(1, changed),
            () -> assertEquals("GOOD", matured.getLabelType()),
            () -> assertEquals("MATURE", matured.getLabelStatus()),
            () -> assertEquals("N", matured.getRejectInferenceFlag()),
            () -> assertTrue(calculationService.isTrainingEligible(released, matured))
        );
    }

    private RejectReleaseBo releaseBo() {
        RejectReleaseBo bo = new RejectReleaseBo();
        bo.setDecisionId(700L);
        bo.setApprovedBy(99L);
        bo.setApprovalNo("APR-1");
        bo.setReleaseReason("小流量放行获取反例");
        bo.setSamplingRate(new BigDecimal("0.5"));
        return bo;
    }

    private long findBucketMissDecisionId(int threshold) {
        for (long id = 1; id < 10000; id++) {
            String hash = DigestUtil.sha256Hex(id + "|55|REJECT_RELEASE");
            int bucket = (int) Math.floorMod(Long.parseLong(hash.substring(0, 8), 16), 10000L);
            if (bucket >= threshold) {
                return id;
            }
        }
        throw new IllegalStateException("未找到未命中桶位 ");
    }
}
