package com.folypay.risk.service;

import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.mapper.RiskDecisionFeatureMapper;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("样本标签自动计算与成熟：短贷/分期口径、未成熟、灰样本、失效与时点校验")
class RiskSampleLabelCalculationServiceTest {

    private final RiskSampleMapper sampleMapper = mock(RiskSampleMapper.class);
    private final RiskSampleLabelMapper labelMapper = mock(RiskSampleLabelMapper.class);
    private final RiskYDefMapper yDefMapper = mock(RiskYDefMapper.class);
    private final RiskEventMapper eventMapper = mock(RiskEventMapper.class);
    private final RiskDecisionFeatureMapper featureMapper = mock(RiskDecisionFeatureMapper.class);
    private final RiskSampleLabelCalculationService service = new RiskSampleLabelCalculationService(sampleMapper,
        labelMapper, yDefMapper, eventMapper, featureMapper, JsonMapper.builder().build());

    private final LocalDateTime observation = LocalDateTime.of(2026, 1, 1, 10, 0);
    private final LocalDateTime performanceEnd = LocalDateTime.of(2026, 4, 1, 10, 0);
    private final LocalDateTime maturedAt = LocalDateTime.of(2026, 4, 2, 8, 0);

    private RiskSample sample;
    private RiskSampleLabel pending;
    private RiskYDef yDef;

    @BeforeEach
    void setUp() {
        sample = new RiskSample();
        sample.setSampleId(100L);
        sample.setDecisionId(900L);
        sample.setLoanContractId(88L);
        sample.setSampleStatus("ACTIVE");
        sample.setRejectFlag("N");
        sample.setObservationTime(observation);
        sample.setPerformanceEndTime(performanceEnd);
        sample.setPointInTimeStatus("PENDING");

        pending = new RiskSampleLabel();
        pending.setLabelId(500L);
        pending.setSampleId(100L);
        pending.setYDefId(30L);
        pending.setYCode("SHORT_LOAN");
        pending.setYVersion("V1");
        pending.setLabelVersion(1);
        pending.setLabelType("INDETERMINATE");
        pending.setLabelValue("");
        pending.setLabelStatus("IMMATURE");
        pending.setObservationTime(observation);
        pending.setPerformanceEndTime(performanceEnd);
        pending.setRejectInferenceFlag("N");

        yDef = new RiskYDef();
        yDef.setYDefId(30L);
        yDef.setYCode("SHORT_LOAN");
        yDef.setVersionNo("V1");
        yDef.setDefinitionJson("{\"productType\":\"SHORT_LOAN\",\"dpdThreshold\":30}");

        when(sampleMapper.selectById(100L)).thenReturn(sample);
        when(sampleMapper.updateById(any(RiskSample.class))).thenReturn(1);
        when(labelMapper.selectPendingCalculation(anyInt())).thenReturn(List.of(pending));
        when(labelMapper.selectLatestBySampleAndYDef(100L, 30L)).thenReturn(pending);
        when(labelMapper.insert(any(RiskSampleLabel.class))).thenReturn(1);
        when(yDefMapper.selectById(30L)).thenReturn(yDef);
        when(featureMapper.selectByDecisionId(900L)).thenReturn(List.of(feature(observation.minusDays(1))));
    }

    @Test
    @DisplayName("短贷按 DPD 阈值成熟为坏样本并输出版本化标签与指标")
    void shouldMatureShortLoanBadSample() {
        when(eventMapper.selectByLoanContractUntil(eq(88L), any())).thenReturn(List.of(
            event("E1", "LOAN_DISBURSED", observation.minusDays(30), null, null, null),
            event("E2", "OVERDUE", observation.plusDays(40), 45, observation.plusDays(10), null)));

        int changed = service.calculateAndMature(maturedAt, 10);

        ArgumentCaptor<RiskSampleLabel> captor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(labelMapper).insert(captor.capture());
        RiskSampleLabel label = captor.getValue();
        assertAll(
            () -> assertEquals(1, changed),
            () -> assertEquals("PASSED", sample.getPointInTimeStatus()),
            () -> assertEquals(2, label.getLabelVersion()),
            () -> assertEquals("BAD", label.getLabelType()),
            () -> assertEquals("MATURE", label.getLabelStatus()),
            () -> assertEquals(0, BigDecimal.valueOf(45).compareTo(label.getNumericValue())),
            () -> assertEquals(performanceEnd, label.getMatureTime()),
            () -> assertEquals("E2", label.getSourceEventId()),
            () -> assertTrue(label.getLabelValue().contains("\"maxDpd\":45")),
            () -> assertTrue(label.getLabelValue().contains("\"everDpd\":45")),
            () -> assertTrue(label.getLabelValue().contains("\"fpd\":45")),
            () -> assertTrue(service.isTrainingEligible(sample, label))
        );
    }

    @Test
    @DisplayName("分期按 FPD 首逾与 Ever DPD 最大逾期口径计算并识别坏样本")
    void shouldCalculateInstallmentFpdAndEverDpd() {
        yDef.setYCode("INSTALLMENT");
        yDef.setDefinitionJson("{\"productType\":\"INSTALLMENT\",\"everDpdThreshold\":30}");
        when(eventMapper.selectByLoanContractUntil(eq(88L), any())).thenReturn(List.of(
            event("E1", "LOAN_DISBURSED", observation, null, null, null),
            event("E2", "OVERDUE", observation.plusDays(5), 3, observation.plusDays(1), null),
            event("E3", "OVERDUE", observation.plusDays(36), 35, observation.plusDays(31), null),
            event("E4", "SETTLED", observation.plusDays(60), null, null, null)));

        int changed = service.calculateAndMature(maturedAt, 10);

        ArgumentCaptor<RiskSampleLabel> captor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(labelMapper).insert(captor.capture());
        RiskSampleLabel label = captor.getValue();
        assertAll(
            () -> assertEquals(1, changed),
            () -> assertEquals("BAD", label.getLabelType()),
            () -> assertEquals("MATURE", label.getLabelStatus()),
            () -> assertTrue(label.getLabelValue().contains("\"productType\":\"INSTALLMENT\"")),
            () -> assertTrue(label.getLabelValue().contains("\"fpd\":3")),
            () -> assertTrue(label.getLabelValue().contains("\"maxDpd\":35")),
            () -> assertTrue(label.getLabelValue().contains("\"everDpd\":35")),
            () -> assertTrue(label.getLabelValue().contains("\"settled\":true")),
            () -> assertEquals(0, BigDecimal.valueOf(35).compareTo(label.getNumericValue()))
        );
    }

    @Test
    @DisplayName("分期正常结清且未达阈值成熟为好样本")
    void shouldMatureInstallmentGoodSample() {
        yDef.setYCode("INSTALLMENT");
        yDef.setDefinitionJson("{\"productType\":\"INSTALLMENT\",\"everDpdThreshold\":30}");
        when(eventMapper.selectByLoanContractUntil(eq(88L), any())).thenReturn(List.of(
            event("E1", "LOAN_DISBURSED", observation, null, null, null),
            event("E2", "OVERDUE", observation.plusDays(5), 10, observation.plusDays(1), null),
            event("E3", "SETTLED", observation.plusDays(60), null, null, null)));

        int changed = service.calculateAndMature(maturedAt, 10);

        ArgumentCaptor<RiskSampleLabel> captor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(labelMapper).insert(captor.capture());
        RiskSampleLabel label = captor.getValue();
        assertAll(
            () -> assertEquals(1, changed),
            () -> assertEquals("GOOD", label.getLabelType()),
            () -> assertEquals("MATURE", label.getLabelStatus()),
            () -> assertTrue(label.getLabelValue().contains("\"fpd\":10")),
            () -> assertTrue(service.isTrainingEligible(sample, label))
        );
    }

    @Test
    @DisplayName("表现期未结束保持未成熟且不生成成熟标签")
    void shouldKeepImmatureBeforePerformanceEnd() {
        when(eventMapper.selectByLoanContractUntil(eq(88L), any())).thenReturn(List.of(
            event("E1", "LOAN_DISBURSED", observation, null, null, null)));
        LabelComputation computation = service.compute(sample, yDef, observation.plusDays(30));

        int changed = service.calculateAndMature(observation.plusDays(30), 10);

        assertAll(
            () -> assertEquals("IMMATURE", computation.labelStatus()),
            () -> assertEquals("INDETERMINATE", computation.labelType()),
            () -> assertEquals(0, changed),
            () -> verify(labelMapper, never()).insert(any(RiskSampleLabel.class))
        );
    }

    @Test
    @DisplayName("展期或部分还款等灰样本不进入训练集")
    void shouldMarkGreySampleAndExcludeFromTraining() {
        when(eventMapper.selectByLoanContractUntil(eq(88L), any())).thenReturn(List.of(
            event("E1", "LOAN_DISBURSED", observation, null, null, null),
            event("E2", "REPAY_VERIFIED", observation.plusDays(40), null, null,
                "{\"grayFlag\":true,\"grayReason\":\"部分还款\"}")));

        int changed = service.calculateAndMature(maturedAt, 10);

        ArgumentCaptor<RiskSampleLabel> captor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(labelMapper).insert(captor.capture());
        RiskSampleLabel label = captor.getValue();
        assertAll(
            () -> assertEquals(1, changed),
            () -> assertEquals("INDETERMINATE", label.getLabelType()),
            () -> assertEquals("GREY", label.getLabelStatus()),
            () -> assertEquals("部分还款", label.getInvalidateReason()),
            () -> assertFalse(service.isTrainingEligible(sample, label))
        );
    }

    @Test
    @DisplayName("超过有效期仍无最终状态标记失效标签")
    void shouldMarkInvalidLabelAfterExpiry() {
        yDef.setDefinitionJson("{\"productType\":\"SHORT_LOAN\",\"dpdThreshold\":30,\"expireAfterDays\":30}");
        when(eventMapper.selectByLoanContractUntil(eq(88L), any())).thenReturn(List.of(
            event("E1", "LOAN_DISBURSED", observation, null, null, null)));
        LocalDateTime afterExpiry = performanceEnd.plusDays(31);

        int changed = service.calculateAndMature(afterExpiry, 10);

        ArgumentCaptor<RiskSampleLabel> captor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(labelMapper).insert(captor.capture());
        RiskSampleLabel label = captor.getValue();
        assertAll(
            () -> assertEquals(1, changed),
            () -> assertEquals("INDETERMINATE", label.getLabelType()),
            () -> assertEquals("INVALID", label.getLabelStatus()),
            () -> assertEquals("LABEL_EXPIRED", label.getInvalidateReason()),
            () -> assertFalse(service.isTrainingEligible(sample, label))
        );
    }

    @Test
    @DisplayName("特征可用时点晚于观察点时点校验失败并阻止标签成熟入训")
    void shouldFailPointInTimeAndBlockTraining() {
        when(featureMapper.selectByDecisionId(900L)).thenReturn(List.of(feature(observation.plusSeconds(1))));
        when(eventMapper.selectByLoanContractUntil(eq(88L), any())).thenReturn(List.of(
            event("E1", "LOAN_DISBURSED", observation, null, null, null),
            event("E2", "OVERDUE", observation.plusDays(40), 45, observation.plusDays(10), null)));

        int changed = service.calculateAndMature(maturedAt, 10);

        assertAll(
            () -> assertEquals(0, changed),
            () -> assertEquals("FAILED", sample.getPointInTimeStatus()),
            () -> verify(sampleMapper).updateById(sample),
            () -> verify(labelMapper, never()).insert(any(RiskSampleLabel.class))
        );
    }

    @Test
    @DisplayName("缺少特征快照时时点校验失败")
    void shouldFailPointInTimeWhenFeatureMissing() {
        when(featureMapper.selectByDecisionId(900L)).thenReturn(List.of());

        String status = service.evaluatePointInTime(sample);

        assertEquals("FAILED", status);
    }

    @Test
    @DisplayName("已计算版本不重复追加，非最新标签跳过避免覆盖")
    void shouldSkipSupersededLabelAndIdempotentVersion() {
        RiskSampleLabel latest = new RiskSampleLabel();
        latest.setLabelId(501L);
        latest.setSampleId(100L);
        latest.setYDefId(30L);
        latest.setLabelVersion(2);
        latest.setLabelType("BAD");
        latest.setLabelStatus("MATURE");
        latest.setLabelValue("{\"maxDpd\":45}");
        when(labelMapper.selectLatestBySampleAndYDef(100L, 30L)).thenReturn(latest);

        int changed = service.calculateAndMature(maturedAt, 10);

        assertAll(
            () -> assertEquals(0, changed),
            () -> verify(labelMapper, never()).insert(any(RiskSampleLabel.class))
        );
    }

    private RiskDecisionFeature feature(LocalDateTime availableTime) {
        RiskDecisionFeature feature = new RiskDecisionFeature();
        feature.setFeatureId(1L);
        feature.setDecisionId(900L);
        feature.setAvailableTime(availableTime);
        return feature;
    }

    private RiskEvent event(String eventId, String type, LocalDateTime occurred, Integer overdueDays,
                            LocalDateTime dueTime, String payload) {
        RiskEvent event = new RiskEvent();
        event.setEventRecordId(eventId.hashCode() & 0x7fffffffL);
        event.setEventId(eventId);
        event.setLoanContractId(88L);
        event.setEventType(type);
        event.setOccurredTime(occurred);
        event.setOverdueDays(overdueDays);
        event.setDueTime(dueTime);
        event.setPayloadData(payload);
        return event;
    }
}
