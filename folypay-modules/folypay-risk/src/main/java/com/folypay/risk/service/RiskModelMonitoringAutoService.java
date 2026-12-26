package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.model.ModelMonitoringAutoWindow;
import com.folypay.risk.core.model.ModelMonitoringExecution;
import com.folypay.risk.core.model.ModelMonitoringReport;
import com.folypay.risk.core.model.ModelMonitoringWindow;
import com.folypay.risk.core.model.ModelPerformanceObservation;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelMonitorSnapshot;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.vo.RiskModelMonitorSnapshotVo;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelMonitorSnapshotMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;

/**
 * 模型监控自动取值：从决策调用证据与成熟样本标签按版本和窗口汇总观察值，
 * 计算并持久化 PSI/KS/AUC/校准/缺失率快照，越界生成告警与评估任务标记。
 */
@RequiredArgsConstructor
@Service
public class RiskModelMonitoringAutoService {

    private static final Set<String> WINDOW_TYPES = Set.of("DAILY", "WEEKLY", "MONTHLY");
    private static final Set<String> BREACH_ALERTS = Set.of("SCORE_PSI_EXCEEDED", "MATURE_AUC_BELOW_GATE",
        "MATURE_KS_BELOW_GATE", "MATURE_CALIBRATION_EXCEEDED");
    private final ModelMonitoringService monitoringService;
    private final RiskDecisionModelMapper decisionModelMapper;
    private final ModelObservationCollector observationCollector;
    private final RiskModelVersionMapper modelVersionMapper;
    private final RiskModelMapper modelMapper;
    private final RiskModelMonitorSnapshotMapper snapshotMapper;
    private final JsonMapper jsonMapper;

    public ModelMonitoringExecution monitor(ModelMonitoringAutoWindow window) {
        validate(window);
        String windowType = StringUtils.isBlank(window.windowType()) ? "DAILY"
            : window.windowType().trim().toUpperCase(Locale.ROOT);
        if (!WINDOW_TYPES.contains(windowType)) {
            throw new ServiceException("不支持的模型监控窗口类型: " + window.windowType());
        }
        RiskModelVersion version = modelVersionMapper.selectById(window.modelVersionId());
        if (version == null) {
            throw new ServiceException("模型版本不存在，无法执行监控: " + window.modelVersionId());
        }
        List<BigDecimal> baselineScores = baselineScores(window);
        List<ModelPerformanceObservation> observations = observationCollector.collect(window.modelVersionId(),
            window.windowStart(), window.windowEnd());
        if (observations.isEmpty()) {
            throw new ServiceException("模型监控窗口内无调用证据: modelVersionId=" + window.modelVersionId());
        }
        ModelMonitoringWindow calculationWindow = new ModelMonitoringWindow(window.modelVersionId(), baselineScores,
            observations, window.maxPsi(), window.maxMissingRate(), window.minAuc(), window.minKs(),
            window.maxCalibrationError());
        ModelMonitoringReport report = monitoringService.monitor(calculationWindow);
        RiskModelMonitorSnapshot snapshot = persistSnapshot(version, windowType, window, report, observations.size());
        return new ModelMonitoringExecution(report, snapshot);
    }

    public List<RiskModelMonitorSnapshotVo> reports(Long modelVersionId, LocalDateTime from, LocalDateTime to,
                                                    String windowType) {
        if (modelVersionId == null) {
            throw new ServiceException("模型监控报告查询缺少模型版本ID");
        }
        String normalizedType = StringUtils.isBlank(windowType) ? null
            : windowType.trim().toUpperCase(Locale.ROOT);
        if (normalizedType != null && !WINDOW_TYPES.contains(normalizedType)) {
            throw new ServiceException("不支持的模型监控窗口类型: " + windowType);
        }
        List<RiskModelMonitorSnapshot> rows = snapshotMapper.selectByVersion(modelVersionId);
        List<RiskModelMonitorSnapshotVo> result = new ArrayList<>();
        if (rows == null) {
            return result;
        }
        for (RiskModelMonitorSnapshot row : rows) {
            if (row == null) {
                continue;
            }
            if (normalizedType != null && !normalizedType.equalsIgnoreCase(row.getWindowType())) {
                continue;
            }
            if (from != null && (row.getWindowStartTime() == null || row.getWindowStartTime().isBefore(from))) {
                continue;
            }
            if (to != null && (row.getWindowEndTime() == null || row.getWindowEndTime().isAfter(to))) {
                continue;
            }
            result.add(toVo(row));
        }
        return result;
    }

    private List<BigDecimal> baselineScores(ModelMonitoringAutoWindow window) {
        if (!window.baselineScores().isEmpty()) {
            if (window.baselineScores().stream().anyMatch(java.util.Objects::isNull)) {
                throw new ServiceException("基线评分不能包含空值");
            }
            return window.baselineScores();
        }
        if (window.baselineStart() == null || window.baselineEnd() == null
            || !window.baselineStart().isBefore(window.baselineEnd())) {
            throw new ServiceException("自动监控缺少有效的基线窗口或基线评分");
        }
        List<RiskDecisionModel> baselineRows = decisionModelMapper.selectByVersionAndWindow(window.modelVersionId(),
            window.baselineStart(), window.baselineEnd());
        List<BigDecimal> scores = new ArrayList<>();
        if (baselineRows != null) {
            for (RiskDecisionModel row : baselineRows) {
                if (row != null && "SUCCESS".equalsIgnoreCase(row.getModelStatus()) && row.getScore() != null) {
                    scores.add(row.getScore());
                }
            }
        }
        if (scores.isEmpty()) {
            throw new ServiceException("模型基线窗口内无可用评分: modelVersionId=" + window.modelVersionId());
        }
        return scores;
    }

    private RiskModelMonitorSnapshot persistSnapshot(RiskModelVersion version, String windowType,
                                                     ModelMonitoringAutoWindow window, ModelMonitoringReport report,
                                                     int sampleCount) {
        LocalDateTime now = LocalDateTime.now();
        RiskModel model = version.getModelId() == null ? null : modelMapper.selectById(version.getModelId());
        RiskModelMonitorSnapshot snapshot = new RiskModelMonitorSnapshot();
        snapshot.setModelId(version.getModelId());
        snapshot.setModelVersionId(version.getModelVersionId());
        snapshot.setModelCode(model == null || StringUtils.isBlank(model.getModelCode())
            ? "MODEL-" + version.getModelId() : model.getModelCode());
        snapshot.setModelVersion(StringUtils.blankToDefault(version.getVersionNo(), ""));
        snapshot.setWindowType(windowType);
        snapshot.setWindowStartTime(window.windowStart());
        snapshot.setWindowEndTime(window.windowEnd());
        snapshot.setSampleCount((long) sampleCount);
        snapshot.setMatureSampleCount((long) report.matureSampleCount());
        snapshot.setPsi(report.scorePsi());
        snapshot.setKs(report.matureKs());
        snapshot.setAuc(report.matureAuc());
        snapshot.setCalibration(report.calibrationError());
        snapshot.setAlertLevel(alertLevel(report));
        snapshot.setMetricsJson(jsonMapper.writeValueAsString(report));
        snapshot.setRemark(report.alerts().isEmpty() ? "" : String.join(",", report.alerts()));
        snapshot.setUpdateTime(now);
        RiskModelMonitorSnapshot existing = snapshotMapper.selectByUnique(window.modelVersionId(), windowType,
            window.windowStart());
        try {
            if (existing != null) {
                snapshot.setSnapshotId(existing.getSnapshotId());
                snapshot.setCreateTime(existing.getCreateTime());
                snapshot.setReportUri(existing.getReportUri());
                if (snapshotMapper.updateById(snapshot) <= 0) {
                    throw new ServiceException("模型监控快照更新失败");
                }
            } else {
                snapshot.setSnapshotId(IdWorker.getId());
                snapshot.setCreateTime(now);
                snapshot.setDelFlag("0");
                snapshot.setReportUri("risk_model_monitor_snapshot:" + snapshot.getSnapshotId());
                if (snapshotMapper.insert(snapshot) <= 0) {
                    throw new ServiceException("模型监控快照保存失败");
                }
            }
        } catch (DuplicateKeyException exception) {
            RiskModelMonitorSnapshot concurrent = snapshotMapper.selectByUnique(window.modelVersionId(), windowType,
                window.windowStart());
            if (concurrent == null) {
                throw new ServiceException("模型监控快照唯一键冲突", exception);
            }
            snapshot.setSnapshotId(concurrent.getSnapshotId());
            snapshot.setCreateTime(concurrent.getCreateTime());
            snapshot.setReportUri(concurrent.getReportUri());
            snapshotMapper.updateById(snapshot);
        }
        return snapshot;
    }

    private String alertLevel(ModelMonitoringReport report) {
        if (report.alerts().isEmpty()) {
            return "NORMAL";
        }
        return report.alerts().stream().anyMatch(BREACH_ALERTS::contains) ? "BREACH" : "WARN";
    }

    private RiskModelMonitorSnapshotVo toVo(RiskModelMonitorSnapshot row) {
        RiskModelMonitorSnapshotVo vo = new RiskModelMonitorSnapshotVo();
        vo.setSnapshotId(row.getSnapshotId());
        vo.setModelId(row.getModelId());
        vo.setModelVersionId(row.getModelVersionId());
        vo.setModelCode(row.getModelCode());
        vo.setModelVersion(row.getModelVersion());
        vo.setWindowType(row.getWindowType());
        vo.setWindowStartTime(row.getWindowStartTime());
        vo.setWindowEndTime(row.getWindowEndTime());
        vo.setSampleCount(row.getSampleCount());
        vo.setMatureSampleCount(row.getMatureSampleCount());
        vo.setPsi(row.getPsi());
        vo.setKs(row.getKs());
        vo.setAuc(row.getAuc());
        vo.setCalibration(row.getCalibration());
        vo.setAlertLevel(row.getAlertLevel());
        vo.setMetricsJson(row.getMetricsJson());
        vo.setReportUri(row.getReportUri());
        vo.setRemark(row.getRemark());
        vo.setCreateTime(row.getCreateTime());
        vo.setUpdateTime(row.getUpdateTime());
        return vo;
    }

    private void validate(ModelMonitoringAutoWindow window) {
        if (window == null || window.modelVersionId() == null) {
            throw new ServiceException("模型自动监控窗口与模型版本ID不能为空");
        }
        if (window.windowStart() == null || window.windowEnd() == null
            || !window.windowStart().isBefore(window.windowEnd())) {
            throw new ServiceException("模型监控观察窗口起止时间非法");
        }
        requireNonNegative(window.maxPsi(), "maxPsi");
        requireNonNegative(window.maxMissingRate(), "maxMissingRate");
        requireNonNegative(window.minAuc(), "minAuc");
        requireNonNegative(window.minKs(), "minKs");
        requireNonNegative(window.maxCalibrationError(), "maxCalibrationError");
    }

    private void requireNonNegative(BigDecimal value, String name) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("模型监控门禁必须大于等于0: " + name);
        }
    }
}
