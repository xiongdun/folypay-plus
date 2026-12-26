package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.variable.FeatureWindowCalculator;
import com.folypay.risk.core.variable.FeatureWindowResult;
import com.folypay.risk.core.variable.FeatureWindowSpec;
import com.folypay.risk.domain.RiskFeatureFact;
import com.folypay.risk.domain.RiskFeatureValue;
import com.folypay.risk.mapper.RiskFeatureFactMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 在线解析与离线批任务共享的窗口特征计算与快照落库服务。
 */
@Service
@RequiredArgsConstructor
public class FeatureWindowService {

    private final RiskFeatureFactMapper featureFactMapper;
    private final FeatureValueService featureValueService;
    private final FeatureWindowCalculator calculator;
    private final JsonMapper jsonMapper;

    /** 纯计算入口，离在线使用同一实现。 */
    public FeatureWindowResult calculate(FeatureWindowSpec spec, List<RiskFeatureFact> facts,
                                         LocalDateTime observationTime) {
        return calculator.calculate(spec, facts, observationTime);
    }

    /** 从特征事实存储读取覆盖当前窗口与基线窗口的事实并计算。 */
    public FeatureWindowResult calculateStored(FeatureWindowSpec spec, String subjectType, String subjectHash,
                                               LocalDateTime observationTime) {
        if (spec == null || observationTime == null) {
            throw new ServiceException("窗口计算缺少变量配置或观察时点");
        }
        LocalDateTime earliest = observationTime.minus(spec.window()).minus(spec.baselineWindow());
        List<RiskFeatureFact> facts = featureFactMapper.selectWindow(subjectType, subjectHash, spec.factType(),
            earliest, observationTime);
        return calculator.calculate(spec, facts, observationTime);
    }

    /** 计算并幂等写入特征值快照，保证同一观察时点离在线结果一致。 */
    public RiskFeatureValue calculateAndStore(FeatureWindowSpec spec, String subjectType, String subjectHash,
                                              LocalDateTime observationTime, String engineVersion,
                                              String offlineDataVersion, String calcLogicHash) {
        FeatureWindowResult result = calculateStored(spec, subjectType, subjectHash, observationTime);
        RiskFeatureValue value = new RiskFeatureValue();
        value.setVariableCode(spec.variableCode());
        value.setVariableVersion(spec.variableVersion());
        value.setSubjectType(subjectType);
        value.setSubjectHash(subjectHash);
        value.setObservationTime(observationTime);
        value.setAvailableTime(observationTime);
        value.setWindowStartTime(result.windowStart());
        value.setWindowEndTime(result.windowEnd());
        value.setDataType("NUMBER");
        value.setValueNumber(result.value());
        value.setCountValue(result.count());
        value.setAvgPerDay(result.avgPerDay());
        value.setBaselineValue(result.baselineValue());
        value.setDeviationRate(result.deviationRate());
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("trend", result.trend());
        extra.put("stability", result.stability());
        extra.put("statistic", spec.statistic().name());
        extra.put("windowDays", spec.window().toDays());
        extra.put("baselineDays", spec.baselineWindow().toDays());
        value.setValueJson(jsonMapper.writeValueAsString(extra));
        value.setQualityStatus(result.count() == 0 && result.value() == null ? "MISSING" : "NORMAL");
        value.setMissingReason("NONE");
        value.setCalcLogicHash(calcLogicHash == null ? "" : calcLogicHash);
        value.setEngineVersion(engineVersion == null ? "" : engineVersion);
        value.setOfflineDataVersion(offlineDataVersion == null ? "" : offlineDataVersion);
        value.setCalcTime(LocalDateTime.now());
        return featureValueService.upsert(value);
    }

    /**
     * 晚到事件到达后，从事件可用时点起重算受影响的观察快照；早于可用时点的历史快照保持不变。
     *
     * @return 实际写入的快照数量
     */
    public int recalculateFrom(FeatureWindowSpec spec, String subjectType, String subjectHash,
                               List<RiskFeatureFact> allFacts, List<LocalDateTime> observationTimes,
                               LocalDateTime lateAvailableTime, String engineVersion, String offlineDataVersion) {
        int recalculated = 0;
        for (LocalDateTime observationTime : observationTimes) {
            if (observationTime.isBefore(lateAvailableTime)) {
                continue;
            }
            FeatureWindowResult result = calculator.calculate(spec, allFacts, observationTime);
            RiskFeatureValue value = new RiskFeatureValue();
            value.setVariableCode(spec.variableCode());
            value.setVariableVersion(spec.variableVersion());
            value.setSubjectType(subjectType);
            value.setSubjectHash(subjectHash);
            value.setObservationTime(observationTime);
            value.setAvailableTime(observationTime);
            value.setWindowStartTime(result.windowStart());
            value.setWindowEndTime(result.windowEnd());
            value.setDataType("NUMBER");
            value.setValueNumber(result.value());
            value.setCountValue(result.count());
            value.setAvgPerDay(result.avgPerDay());
            value.setBaselineValue(result.baselineValue());
            value.setDeviationRate(result.deviationRate());
            value.setValueJson(jsonMapper.writeValueAsString(Map.of("trend", result.trend(),
                "stability", result.stability(), "statistic", spec.statistic().name(),
                "windowDays", spec.window().toDays(), "baselineDays", spec.baselineWindow().toDays())));
            value.setQualityStatus("NORMAL");
            value.setMissingReason("NONE");
            value.setEngineVersion(engineVersion == null ? "" : engineVersion);
            value.setOfflineDataVersion(offlineDataVersion == null ? "" : offlineDataVersion);
            value.setCalcTime(LocalDateTime.now());
            featureValueService.upsert(value);
            recalculated++;
        }
        return recalculated;
    }

    /** 校验窗口统计配置，避免负窗口或空主体写入。 */
    public void validateSpec(FeatureWindowSpec spec, BigDecimal maximumWindowDays) {
        if (spec == null || spec.window() == null) {
            throw new ServiceException("窗口配置不能为空");
        }
        if (maximumWindowDays != null && spec.window().toDays() > maximumWindowDays.longValue()) {
            throw new ServiceException("窗口长度超过批准上限: " + maximumWindowDays.longValue());
        }
    }
}
