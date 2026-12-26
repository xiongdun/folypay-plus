package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.model.ModelMonitoringAlertPublisher;
import com.folypay.risk.core.model.ModelMonitoringAutoWindow;
import com.folypay.risk.core.model.ModelMonitoringCalculator;
import com.folypay.risk.core.model.ModelMonitoringExecution;
import com.folypay.risk.core.model.ModelMonitoringReport;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelMonitorSnapshot;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.vo.RiskModelMonitorSnapshotVo;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelMonitorSnapshotMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("模型监控自动取值、窗口快照、告警任务与版本隔离")
class RiskModelMonitoringAutoServiceTest {

    private final RiskDecisionModelMapper decisionMapper = mock(RiskDecisionModelMapper.class);
    private final RiskSampleMapper sampleMapper = mock(RiskSampleMapper.class);
    private final RiskSampleLabelMapper labelMapper = mock(RiskSampleLabelMapper.class);
    private final RiskModelVersionMapper versionMapper = mock(RiskModelVersionMapper.class);
    private final RiskModelMapper modelMapper = mock(RiskModelMapper.class);
    private final RiskModelMonitorSnapshotMapper snapshotMapper = mock(RiskModelMonitorSnapshotMapper.class);
    private final ModelMonitoringAlertPublisher publisher = mock(ModelMonitoringAlertPublisher.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final ModelObservationCollector observationCollector = new ModelObservationCollector(decisionMapper,
        sampleMapper, labelMapper, jsonMapper);
    private final RiskModelMonitoringAutoService service = new RiskModelMonitoringAutoService(
        new ModelMonitoringService(new ModelMonitoringCalculator(), publisher), decisionMapper, observationCollector,
        versionMapper, modelMapper, snapshotMapper, jsonMapper);
    private final LocalDateTime baselineStart = LocalDateTime.of(2026, 9, 1, 0, 0);
    private final LocalDateTime baselineEnd = LocalDateTime.of(2026, 10, 1, 0, 0);
    private final LocalDateTime windowStart = LocalDateTime.of(2026, 11, 1, 0, 0);
    private final LocalDateTime windowEnd = LocalDateTime.of(2026, 12, 1, 0, 0);

    @BeforeEach
    void setUp() {
        RiskModelVersion version = new RiskModelVersion();
        version.setModelVersionId(1L);
        version.setModelId(10L);
        version.setVersionNo("V1");
        when(versionMapper.selectById(1L)).thenReturn(version);
        RiskModel model = new RiskModel();
        model.setModelId(10L);
        model.setModelCode("APP_SCORE");
        when(modelMapper.selectById(10L)).thenReturn(model);
        when(snapshotMapper.insert(any(RiskModelMonitorSnapshot.class))).thenReturn(1);
        when(snapshotMapper.updateById(any(RiskModelMonitorSnapshot.class))).thenReturn(1);
    }

    @Test
    @DisplayName("自动汇总稳定窗口评分与成熟标签，无告警并保存 NORMAL 快照")
    void shouldAutoCollectStableWindowAndPersistSnapshot() {
        when(decisionMapper.selectByVersionAndWindow(eq(1L), eq(baselineStart), eq(baselineEnd)))
            .thenReturn(scores(0.10, 0.20, 0.80, 0.90));
        when(decisionMapper.selectByVersionAndWindow(eq(1L), eq(windowStart), eq(windowEnd)))
            .thenReturn(currentRows());
        stubLabel(101L, "MATURE", "GOOD", "N");
        stubLabel(102L, "MATURE", "GOOD", "N");
        stubLabel(103L, "MATURE", "BAD", "N");
        stubLabel(104L, "MATURE", "BAD", "N");

        ModelMonitoringExecution execution = service.monitor(window(new BigDecimal("0.10"),
            new BigDecimal("0.20"), new BigDecimal("0.70"), new BigDecimal("0.20"), new BigDecimal("0.05")));

        ArgumentCaptor<RiskModelMonitorSnapshot> captor = ArgumentCaptor.forClass(RiskModelMonitorSnapshot.class);
        verify(snapshotMapper).insert(captor.capture());
        RiskModelMonitorSnapshot snapshot = captor.getValue();
        assertAll(
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(execution.report().scorePsi())),
            () -> assertEquals(4, execution.report().matureSampleCount()),
            () -> assertEquals(0, new BigDecimal("0.5").compareTo(execution.report().matureBadRate())),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(execution.report().matureAuc())),
            () -> assertEquals(0, BigDecimal.ONE.compareTo(execution.report().matureKs())),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(execution.report().calibrationError())),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(execution.report().inputMissingRate())),
            () -> assertTrue(execution.report().alerts().isEmpty()),
            () -> assertFalse(execution.report().evaluationTaskRequired()),
            () -> assertEquals("NORMAL", snapshot.getAlertLevel()),
            () -> assertEquals("APP_SCORE", snapshot.getModelCode()),
            () -> assertEquals("V1", snapshot.getModelVersion()),
            () -> assertEquals("DAILY", snapshot.getWindowType()),
            () -> assertEquals(windowStart, snapshot.getWindowStartTime()),
            () -> assertEquals(windowEnd, snapshot.getWindowEndTime()),
            () -> assertEquals(4L, snapshot.getSampleCount()),
            () -> assertEquals(4L, snapshot.getMatureSampleCount()),
            () -> assertTrue(snapshot.getMetricsJson().contains("\"matureAuc\":1"))
        );
        verify(publisher, never()).publish(any());
    }

    @Test
    @DisplayName("评分漂移、缺失、成熟效果下降与校准越界触发告警、评估任务与 BREACH 快照")
    void shouldAlertAndPersistBreachSnapshotWhenGatesExceeded() {
        when(decisionMapper.selectByVersionAndWindow(eq(1L), eq(baselineStart), eq(baselineEnd)))
            .thenReturn(scores(0.10, 0.20, 0.80, 0.90));
        List<RiskDecisionModel> drifted = List.of(
            evidence(201L, 0.95, "{\"badProbability\":0.20}", "[]"),
            evidence(202L, 0.95, "{\"badProbability\":0.20}",
                "[{\"variableCode\":\"income\",\"missing\":true}]"),
            evidence(203L, 0.95, "{\"badProbability\":0.20}", "[]"),
            evidence(204L, 0.95, "{\"badProbability\":0.20}", "[]"));
        when(decisionMapper.selectByVersionAndWindow(eq(1L), eq(windowStart), eq(windowEnd))).thenReturn(drifted);
        stubLabel(201L, "MATURE", "GOOD", "N");
        stubLabel(202L, "MATURE", "GOOD", "N");
        stubLabel(203L, "MATURE", "BAD", "N");
        stubLabel(204L, "MATURE", "BAD", "Y");

        ModelMonitoringExecution execution = service.monitor(window(new BigDecimal("0.10"),
            new BigDecimal("0.20"), new BigDecimal("0.70"), new BigDecimal("0.20"), new BigDecimal("0.05")));
        ModelMonitoringReport report = execution.report();

        assertAll(
            () -> assertTrue(report.scorePsi().compareTo(new BigDecimal("0.10")) > 0),
            () -> assertEquals(0, new BigDecimal("0.25").compareTo(report.inputMissingRate())),
            () -> assertEquals(3, report.matureSampleCount()),
            () -> assertEquals(0, new BigDecimal("0.5").compareTo(report.matureAuc())),
            () -> assertEquals(0, BigDecimal.ZERO.compareTo(report.matureKs())),
            () -> assertEquals(0, new BigDecimal("0.133333").compareTo(report.calibrationError().abs())),
            () -> assertTrue(report.alerts().contains("SCORE_PSI_EXCEEDED")),
            () -> assertTrue(report.alerts().contains("INPUT_MISSING_RATE_EXCEEDED")),
            () -> assertTrue(report.alerts().contains("MATURE_AUC_BELOW_GATE")),
            () -> assertTrue(report.alerts().contains("MATURE_KS_BELOW_GATE")),
            () -> assertTrue(report.alerts().contains("MATURE_CALIBRATION_EXCEEDED")),
            () -> assertTrue(report.evaluationTaskRequired()),
            () -> assertEquals("BREACH", execution.snapshot().getAlertLevel()),
            () -> assertTrue(execution.snapshot().getRemark().contains("SCORE_PSI_EXCEEDED"))
        );
        verify(publisher).publish(report);
    }

    @Test
    @DisplayName("自动取值严格按模型版本隔离，未知版本或无窗口证据拒绝执行")
    void shouldIsolateByModelVersion() {
        when(decisionMapper.selectByVersionAndWindow(eq(1L), any(), any())).thenReturn(List.of());
        when(decisionMapper.selectByVersionAndWindow(eq(2L), eq(baselineStart), eq(baselineEnd)))
            .thenReturn(scores(0.10, 0.20, 0.80, 0.90));
        when(decisionMapper.selectByVersionAndWindow(eq(2L), eq(windowStart), eq(windowEnd)))
            .thenReturn(scores(0.10, 0.20, 0.80, 0.90));
        RiskModelVersion v2 = new RiskModelVersion();
        v2.setModelVersionId(2L);
        v2.setModelId(10L);
        v2.setVersionNo("V2");
        when(versionMapper.selectById(2L)).thenReturn(v2);
        for (RiskDecisionModel row : scores(0.10, 0.20, 0.80, 0.90)) {
            row.setModelVersionId(2L);
        }

        assertThrows(ServiceException.class, () -> service.monitor(window(new BigDecimal("0.10"),
            new BigDecimal("0.20"), new BigDecimal("0.70"), new BigDecimal("0.20"), new BigDecimal("0.05"))));
        ModelMonitoringExecution v2Execution = service.monitor(new ModelMonitoringAutoWindow(2L, "WEEKLY",
            windowStart, windowEnd, baselineStart, baselineEnd, List.of(), new BigDecimal("0.10"),
            new BigDecimal("0.20"), new BigDecimal("0.70"), new BigDecimal("0.20"), new BigDecimal("0.05")));

        assertAll(
            () -> assertEquals("WEEKLY", v2Execution.snapshot().getWindowType()),
            () -> assertEquals("V2", v2Execution.snapshot().getModelVersion()),
            () -> verify(decisionMapper, times(1)).selectByVersionAndWindow(eq(1L), any(), any()),
            () -> verify(decisionMapper, times(2)).selectByVersionAndWindow(eq(2L), any(), any()),
            () -> assertThrows(ServiceException.class, () -> service.monitor(new ModelMonitoringAutoWindow(99L,
                "DAILY", windowStart, windowEnd, baselineStart, baselineEnd, List.of(), BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO)))
        );
    }

    @Test
    @DisplayName("相同版本与窗口重复触发幂等更新既有快照，查询支持按窗口类型和时间过滤")
    void shouldUpsertByUniqueKeyAndQueryHistory() {
        RiskModelMonitorSnapshot existing = new RiskModelMonitorSnapshot();
        existing.setSnapshotId(88L);
        existing.setCreateTime(windowStart);
        existing.setReportUri("risk_model_monitor_snapshot:88");
        when(snapshotMapper.selectByUnique(1L, "DAILY", windowStart)).thenReturn(existing);
        when(decisionMapper.selectByVersionAndWindow(eq(1L), eq(windowStart), eq(windowEnd)))
            .thenReturn(currentRows());
        stubLabel(101L, "MATURE", "GOOD", "N");
        stubLabel(102L, "MATURE", "GOOD", "N");
        stubLabel(103L, "MATURE", "BAD", "N");
        stubLabel(104L, "MATURE", "BAD", "N");

        ModelMonitoringExecution execution = service.monitor(new ModelMonitoringAutoWindow(1L, "DAILY",
            windowStart, windowEnd, baselineStart, baselineEnd, List.of(new BigDecimal("0.10"),
            new BigDecimal("0.20"), new BigDecimal("0.80"), new BigDecimal("0.90")), new BigDecimal("0.10"),
            new BigDecimal("0.20"), new BigDecimal("0.70"), new BigDecimal("0.20"), new BigDecimal("0.05")));

        RiskModelMonitorSnapshot daily = snapshot(1L, "DAILY", windowStart, windowEnd, "NORMAL");
        RiskModelMonitorSnapshot monthly = snapshot(2L, "MONTHLY", windowStart, windowEnd, "BREACH");
        when(snapshotMapper.selectByVersion(1L)).thenReturn(List.of(daily, monthly));
        List<RiskModelMonitorSnapshotVo> reports = service.reports(1L, windowStart, windowEnd, "daily");

        assertAll(
            () -> assertEquals(88L, execution.snapshot().getSnapshotId()),
            () -> verify(snapshotMapper).updateById(any(RiskModelMonitorSnapshot.class)),
            () -> verify(snapshotMapper, never()).insert(any(RiskModelMonitorSnapshot.class)),
            () -> verify(decisionMapper, never()).selectByVersionAndWindow(eq(1L), eq(baselineStart),
                eq(baselineEnd)),
            () -> assertEquals(1, reports.size()),
            () -> assertEquals("APP_SCORE", reports.getFirst().getModelCode()),
            () -> assertEquals("DAILY", reports.getFirst().getWindowType()),
            () -> assertEquals("NORMAL", reports.getFirst().getAlertLevel()),
            () -> assertThrows(ServiceException.class, () -> service.reports(null, null, null, null)),
            () -> assertThrows(ServiceException.class, () -> service.reports(1L, null, null, "YEARLY"))
        );
    }

    private ModelMonitoringAutoWindow window(BigDecimal maxPsi, BigDecimal maxMissingRate, BigDecimal minAuc,
                                             BigDecimal minKs, BigDecimal maxCalibrationError) {
        return new ModelMonitoringAutoWindow(1L, "DAILY", windowStart, windowEnd, baselineStart, baselineEnd,
            List.of(), maxPsi, maxMissingRate, minAuc, minKs, maxCalibrationError);
    }

    private List<RiskDecisionModel> scores(double... values) {
        List<RiskDecisionModel> rows = new java.util.ArrayList<>();
        long id = 1;
        for (double value : values) {
            rows.add(evidence(id++, value, "{}", "[]"));
        }
        return rows;
    }

    private List<RiskDecisionModel> currentRows() {
        return List.of(
            evidence(101L, 0.10, "{\"badProbability\":0.10}", "[]"),
            evidence(102L, 0.20, "{\"badProbability\":0.20}", "[]"),
            evidence(103L, 0.80, "{\"badProbability\":0.80}", "[]"),
            evidence(104L, 0.90, "{\"badProbability\":0.90}", "[]"));
    }

    private RiskDecisionModel evidence(Long decisionId, double score, String outputData, String contributionJson) {
        RiskDecisionModel evidence = new RiskDecisionModel();
        evidence.setDecisionId(decisionId);
        evidence.setModelVersionId(1L);
        evidence.setModelStatus("SUCCESS");
        evidence.setScore(BigDecimal.valueOf(score));
        evidence.setOutputData(outputData);
        evidence.setContributionJson(contributionJson);
        return evidence;
    }

    private void stubLabel(Long decisionId, String status, String type, String rejectInference) {
        RiskSample sample = new RiskSample();
        sample.setSampleId(decisionId + 1000);
        when(sampleMapper.selectByDecisionId(decisionId)).thenReturn(List.of(sample));
        RiskSampleLabel label = new RiskSampleLabel();
        label.setLabelStatus(status);
        label.setLabelType(type);
        label.setRejectInferenceFlag(rejectInference);
        when(labelMapper.selectLatestBySampleId(decisionId + 1000)).thenReturn(label);
    }

    private RiskModelMonitorSnapshot snapshot(Long id, String windowType, LocalDateTime start, LocalDateTime end,
                                              String alertLevel) {
        RiskModelMonitorSnapshot snapshot = new RiskModelMonitorSnapshot();
        snapshot.setSnapshotId(id);
        snapshot.setModelId(10L);
        snapshot.setModelVersionId(1L);
        snapshot.setModelCode("APP_SCORE");
        snapshot.setModelVersion("V1");
        snapshot.setWindowType(windowType);
        snapshot.setWindowStartTime(start);
        snapshot.setWindowEndTime(end);
        snapshot.setAlertLevel(alertLevel);
        return snapshot;
    }
}
