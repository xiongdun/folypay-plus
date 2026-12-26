package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("拒绝推断口径、方法、权重版本、入模权重与观测/推断效果报告")
class RejectInferenceServiceTest {

    private final RiskSampleMapper sampleMapper = mock(RiskSampleMapper.class);
    private final RiskSampleLabelMapper labelMapper = mock(RiskSampleLabelMapper.class);
    private final RiskModelVersionMapper versionMapper = mock(RiskModelVersionMapper.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final RejectInferenceService service = new RejectInferenceService(sampleMapper, labelMapper,
        versionMapper, jsonMapper);

    private RiskSample rejected;
    private RiskSampleLabel initialLabel;

    @BeforeEach
    void setUp() {
        rejected = new RiskSample();
        rejected.setSampleId(100L);
        rejected.setSampleNo("DS-700-DECISION_REJECT");
        rejected.setDecisionId(700L);
        rejected.setSampleType("DECISION_REJECT");
        rejected.setSampleStatus("ACTIVE");
        rejected.setRejectFlag("Y");
        rejected.setSampleWeight(BigDecimal.ONE);
        rejected.setRemark("result=REJECT");

        initialLabel = new RiskSampleLabel();
        initialLabel.setLabelId(500L);
        initialLabel.setSampleId(100L);
        initialLabel.setYDefId(30L);
        initialLabel.setYCode("SHORT_LOAN");
        initialLabel.setYVersion("V1");
        initialLabel.setLabelVersion(1);
        initialLabel.setLabelType("NOT_APPLICABLE");
        initialLabel.setLabelStatus("NOT_APPLICABLE");
        initialLabel.setRejectInferenceFlag("N");

        when(sampleMapper.selectById(100L)).thenReturn(rejected);
        when(sampleMapper.updateById(any(RiskSample.class))).thenReturn(1);
        when(labelMapper.selectLatestBySampleId(100L)).thenReturn(initialLabel);
        when(labelMapper.insert(any(RiskSampleLabel.class))).thenReturn(1);
    }

    @Test
    @DisplayName("IPW 口径计算逆抽样权重、写入推断方法/权重版本并追加独立拒绝推断标签")
    void shouldInferRejectedSampleWithIpw() {
        RejectInferenceConfig config = new RejectInferenceConfig("IPW", "W1", new BigDecimal("0.2"),
            new BigDecimal("0.15"), null);

        RejectInferenceResult result = service.infer(100L, config);

        ArgumentCaptor<RiskSampleLabel> labelCaptor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(labelMapper).insert(labelCaptor.capture());
        RiskSampleLabel label = labelCaptor.getValue();
        assertAll(
            () -> assertEquals("IPW", result.method()),
            () -> assertEquals("W1", result.weightVersion()),
            () -> assertEquals(0, new BigDecimal("5").compareTo(result.weight())),
            () -> assertEquals("IPW", rejected.getRejectInferenceMethod()),
            () -> assertEquals(0, new BigDecimal("5").compareTo(rejected.getSampleWeight())),
            () -> assertEquals("REJECT_INFERENCE", rejected.getSampleType()),
            () -> assertTrue(rejected.getRemark().contains("weightVersion")),
            () -> assertTrue(rejected.getRemark().contains("W1")),
            () -> assertEquals(2, label.getLabelVersion()),
            () -> assertEquals("REJECT_INFERENCE", label.getLabelType()),
            () -> assertEquals("MATURE", label.getLabelStatus()),
            () -> assertEquals("Y", label.getRejectInferenceFlag()),
            () -> assertEquals(0, new BigDecimal("0.15").compareTo(label.getNumericValue())),
            () -> assertTrue(label.getLabelValue().contains("\"method\":\"IPW\"")),
            () -> assertTrue(label.getLabelValue().contains("\"weightVersion\":\"W1\"")),
            () -> assertFalse("GOOD".equals(label.getLabelType()) || "BAD".equals(label.getLabelType()))
        );
    }

    @Test
    @DisplayName("PARZEN 与 HECKMAN 按口径计算权重并拒绝非法配置")
    void shouldSupportParzenHeckmanAndValidateConfig() {
        RejectInferenceConfig parzen = new RejectInferenceConfig("PARZEN", "W2", null,
            new BigDecimal("0.2"), null);
        RejectInferenceResult parzenResult = service.infer(100L, parzen);

        assertEquals(new BigDecimal("0.250000"), parzenResult.weight());

        rejected.setSampleWeight(BigDecimal.ONE);
        RejectInferenceConfig heckman = new RejectInferenceConfig("HECKMAN", "W3", null,
            new BigDecimal("0.25"), new BigDecimal("1.5"));
        RejectInferenceResult heckmanResult = service.infer(100L, heckman);

        assertEquals(new BigDecimal("2.500000"), heckmanResult.weight());
        assertAll(
            () -> assertThrows(ServiceException.class, () -> service.infer(100L,
                new RejectInferenceConfig("IPW", "W4", null, new BigDecimal("0.2"), null))),
            () -> assertThrows(ServiceException.class, () -> service.infer(100L,
                new RejectInferenceConfig("PARZEN", "W4", null, BigDecimal.ONE, null))),
            () -> assertThrows(ServiceException.class, () -> service.infer(100L,
                new RejectInferenceConfig("HECKMAN", "W4", null, new BigDecimal("0.2"), null))),
            () -> assertThrows(ServiceException.class, () -> service.infer(100L,
                new RejectInferenceConfig("UNKNOWN", "W4", new BigDecimal("0.2"), new BigDecimal("0.2"), null)))
        );
    }

    @Test
    @DisplayName("非拒绝样本或已有真实借据样本禁止执行拒绝推断")
    void shouldRejectInferenceForObservedSamples() {
        RiskSample observed = new RiskSample();
        observed.setSampleId(101L);
        observed.setSampleStatus("ACTIVE");
        observed.setRejectFlag("N");
        when(sampleMapper.selectById(101L)).thenReturn(observed);
        RejectInferenceConfig config = new RejectInferenceConfig("IPW", "W1", new BigDecimal("0.2"),
            new BigDecimal("0.15"), null);

        rejected.setLoanContractId(88L);

        assertAll(
            () -> assertThrows(ServiceException.class, () -> service.infer(101L, config)),
            () -> assertThrows(ServiceException.class, () -> service.infer(100L, config)),
            () -> verify(labelMapper, never()).insert(any(RiskSampleLabel.class))
        );
    }

    @Test
    @DisplayName("报告与入模样本分别统计观测样本和推断样本权重与坏率")
    void shouldReportObservedAndInferredSeparately() {
        RiskSample observedGood = sample(201L, "N", new BigDecimal("1"), "N");
        RiskSample observedBad = sample(202L, "N", new BigDecimal("2"), "N");
        RiskSample inferred = sample(203L, "Y", new BigDecimal("5"), "Y");
        RiskSampleLabel goodLabel = label(601L, 201L, "GOOD", "MATURE", BigDecimal.ZERO, "N", "{}");
        RiskSampleLabel badLabel = label(602L, 202L, "BAD", "MATURE", BigDecimal.ONE, "N", "{}");
        RiskSampleLabel inferenceLabel = label(603L, 203L, "REJECT_INFERENCE", "MATURE",
            new BigDecimal("0.2"), "Y", "{\"method\":\"IPW\",\"weightVersion\":\"W1\"}");
        when(sampleMapper.selectById(201L)).thenReturn(observedGood);
        when(sampleMapper.selectById(202L)).thenReturn(observedBad);
        when(sampleMapper.selectById(203L)).thenReturn(inferred);
        when(labelMapper.selectLatestBySampleId(201L)).thenReturn(goodLabel);
        when(labelMapper.selectLatestBySampleId(202L)).thenReturn(badLabel);
        when(labelMapper.selectLatestBySampleId(203L)).thenReturn(inferenceLabel);

        List<WeightedTrainingSample> rows = service.assembleTrainingSamples(List.of(201L, 202L, 203L));
        RejectInferenceReport report = service.report(List.of(201L, 202L, 203L));

        assertAll(
            () -> assertEquals(3, rows.size()),
            () -> assertTrue(rows.stream().anyMatch(row -> row.inferred() && "IPW".equals(row.inferenceMethod())
                && "W1".equals(row.weightVersion()) && new BigDecimal("5").compareTo(row.weight()) == 0)),
            () -> assertTrue(rows.stream().anyMatch(row -> !row.inferred() && "BAD".equals(row.labelType())
                && new BigDecimal("2").compareTo(row.weight()) == 0)),
            () -> assertEquals(2, report.observed().sampleCount()),
            () -> assertEquals(1, report.observed().goodCount()),
            () -> assertEquals(1, report.observed().badCount()),
            () -> assertEquals(new BigDecimal("0.5000"), report.observed().badRate()),
            () -> assertEquals(new BigDecimal("0.6667"), report.observed().weightedBadRate()),
            () -> assertEquals(new BigDecimal("1.500000"), report.observed().averageWeight()),
            () -> assertEquals(1, report.inferred().sampleCount()),
            () -> assertEquals(new BigDecimal("0.2000"), report.inferred().badRate()),
            () -> assertEquals(new BigDecimal("0.2000"), report.inferred().weightedBadRate()),
            () -> assertEquals(new BigDecimal("5.000000"), report.inferred().averageWeight()),
            () -> assertEquals(new BigDecimal("0.3750"), report.combinedWeightedBadRate()),
            () -> assertEquals(List.of("IPW"), report.inferenceMethods()),
            () -> assertEquals(List.of("W1"), report.weightVersions())
        );
    }

    @Test
    @DisplayName("冻结拒绝推断口径、参数与权重版本到模型版本训练范围")
    void shouldFreezeRejectInferenceToModelVersion() {
        RiskModelVersion version = new RiskModelVersion();
        version.setModelVersionId(300L);
        version.setVersionStatus("DRAFT");
        version.setTrainingScope("{\"channel\":\"APP\"}");
        when(versionMapper.selectById(300L)).thenReturn(version);
        when(versionMapper.updateById(any(RiskModelVersion.class))).thenReturn(1);
        RiskSample observedGood = sample(201L, "N", BigDecimal.ONE, "N");
        RiskSample observedBad = sample(202L, "N", new BigDecimal("2"), "N");
        RiskSample inferred = sample(203L, "Y", new BigDecimal("5"), "Y");
        when(sampleMapper.selectById(201L)).thenReturn(observedGood);
        when(sampleMapper.selectById(202L)).thenReturn(observedBad);
        when(sampleMapper.selectById(203L)).thenReturn(inferred);
        when(labelMapper.selectLatestBySampleId(201L)).thenReturn(
            label(601L, 201L, "GOOD", "MATURE", BigDecimal.ZERO, "N", "{}"));
        when(labelMapper.selectLatestBySampleId(202L)).thenReturn(
            label(602L, 202L, "BAD", "MATURE", BigDecimal.ONE, "N", "{}"));
        when(labelMapper.selectLatestBySampleId(203L)).thenReturn(
            label(603L, 203L, "REJECT_INFERENCE", "MATURE", new BigDecimal("0.2"), "Y",
                "{\"method\":\"IPW\",\"weightVersion\":\"W1\"}"));
        RejectInferenceConfig config = new RejectInferenceConfig("IPW", "W1", new BigDecimal("0.2"),
            new BigDecimal("0.2"), null);

        RejectInferenceReport report = service.freezeToModelVersion(300L, config, List.of(201L, 202L, 203L));

        assertAll(
            () -> assertNotNull(report),
            () -> assertEquals(3L, version.getTrainingSampleCount()),
            () -> assertTrue(version.getTrainingScope().contains("\"channel\":\"APP\"")),
            () -> assertTrue(version.getTrainingScope().contains("\"rejectInference\"")),
            () -> assertTrue(version.getTrainingScope().contains("\"method\":\"IPW\"")),
            () -> assertTrue(version.getTrainingScope().contains("\"weightVersion\":\"W1\"")),
            () -> assertTrue(version.getTrainingScope().contains("\"samplingRate\":0.2")),
            () -> assertTrue(version.getTrainingScope().contains("\"observed\"")),
            () -> assertTrue(version.getTrainingScope().contains("\"inferred\"")),
            () -> assertTrue(version.getTrainingScope().contains("\"combinedWeightedBadRate\":0.3750")),
            () -> verify(versionMapper).updateById(version)
        );
    }

    @Test
    @DisplayName("已批准或部署模型版本不允许再冻结拒绝推断口径")
    void shouldRejectFreezeForImmutableVersion() {
        RiskModelVersion version = new RiskModelVersion();
        version.setModelVersionId(300L);
        version.setVersionStatus("APPROVED");
        when(versionMapper.selectById(300L)).thenReturn(version);
        RejectInferenceConfig config = new RejectInferenceConfig("IPW", "W1", new BigDecimal("0.2"),
            new BigDecimal("0.2"), null);

        assertAll(
            () -> assertThrows(ServiceException.class,
                () -> service.freezeToModelVersion(300L, config, List.of(201L))),
            () -> assertNull(version.getTrainingScope()),
            () -> verify(versionMapper, never()).updateById(any(RiskModelVersion.class))
        );
    }

    private RiskSample sample(Long id, String rejectFlag, BigDecimal weight, String inferredFlag) {
        RiskSample sample = new RiskSample();
        sample.setSampleId(id);
        sample.setSampleStatus("ACTIVE");
        sample.setRejectFlag(rejectFlag);
        sample.setSampleWeight(weight);
        sample.setRejectInferenceMethod("Y".equals(inferredFlag) ? "IPW" : "");
        return sample;
    }

    private RiskSampleLabel label(Long labelId, Long sampleId, String type, String status, BigDecimal numeric,
                                  String inferenceFlag, String value) {
        RiskSampleLabel label = new RiskSampleLabel();
        label.setLabelId(labelId);
        label.setSampleId(sampleId);
        label.setLabelType(type);
        label.setLabelStatus(status);
        label.setNumericValue(numeric);
        label.setRejectInferenceFlag(inferenceFlag);
        label.setLabelValue(value);
        return label;
    }
}
