package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.model.ModelChallengerArmMetrics;
import com.folypay.risk.core.model.ModelChallengerEvaluation;
import com.folypay.risk.core.model.ModelPerformanceObservation;
import com.folypay.risk.core.strategy.ExperimentEvaluationResult;
import com.folypay.risk.core.strategy.ExperimentPromotionGate;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.bo.RiskExperimentBo;
import com.folypay.risk.domain.vo.RiskExperimentVo;
import com.folypay.risk.mapper.RiskExperimentMapper;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 模型冠军挑战者实验：稳定哈希分流、按版本隔离汇总成熟表现、晋级门禁与审批，
 * 以及退出或降级时回落到原冠军并完整保留历史证据。
 */
@RequiredArgsConstructor
@Service
public class ModelChallengerService {

    private static final Set<String> EDITABLE_STATUSES = Set.of("DRAFT", "PAUSED", "REJECTED");
    private static final Set<String> ONLINE_APPROVED_STATUSES = Set.of("APPROVED", "DEPLOYED", "CHALLENGER",
        "STANDBY", "DEGRADED");

    private final RiskExperimentMapper experimentMapper;
    private final RiskModelMapper modelMapper;
    private final RiskModelVersionMapper modelVersionMapper;
    private final IRiskModelVersionService modelVersionService;
    private final ModelObservationCollector observationCollector;
    private final ExperimentPromotionGate promotionGate;
    private final JsonMapper jsonMapper;

    @Autowired(required = false)
    private RiskDecisionArtifactCache decisionArtifactCache;

    public RiskExperimentVo createExperiment(RiskExperimentBo bo) {
        if (bo == null) {
            throw new ServiceException("模型挑战者实验不能为空");
        }
        RiskExperiment experiment = MapstructUtils.convert(bo, RiskExperiment.class);
        experiment.setExperimentId(IdWorker.getId());
        experiment.setSubjectType("MODEL");
        validateExperiment(experiment);
        experiment.setExperimentStatus("DRAFT");
        experiment.setSampleCount(0L);
        experiment.setMatureSampleCount(0L);
        experiment.setResultSummary("");
        experiment.setPromotionApprover("");
        experiment.setPromotionOpinion("");
        experiment.setPromotionTime(null);
        try {
            if (experimentMapper.insert(experiment) <= 0) {
                throw new ServiceException("模型挑战者实验保存失败");
            }
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("实验编码已存在: " + experiment.getExperimentCode(), exception);
        }
        bo.setExperimentId(experiment.getExperimentId());
        return MapstructUtils.convert(experiment, RiskExperimentVo.class);
    }

    public RiskExperimentVo start(Long experimentId, LocalDateTime now) {
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!EDITABLE_STATUSES.contains(experiment.getExperimentStatus())) {
            throw new ServiceException("仅草稿、暂停或被拒绝的模型挑战者实验可以启动");
        }
        LocalDateTime current = now == null ? LocalDateTime.now() : now;
        if (experiment.getEndTime() != null && !current.isBefore(experiment.getEndTime())) {
            throw new ServiceException("模型挑战者实验已结束，不能启动");
        }
        assertLoadable(experiment.getChampionVersionId());
        assertLoadable(experiment.getChallengerVersionId());
        experiment.setExperimentStatus("RUNNING");
        experiment.setUpdateTime(current);
        updateExperiment(experiment);
        return toVo(experiment);
    }

    /**
     * 稳定分组：同一实验与决策键始终落到同一版本；范围不匹配或未运行时回落冠军。
     */
    public Long routeVersion(Long championVersionId, Object assignmentKey, Long productId, String channel,
                             String customerGroup, LocalDateTime now) {
        if (championVersionId == null) {
            return null;
        }
        LocalDateTime current = now == null ? LocalDateTime.now() : now;
        RiskExperiment experiment = experimentMapper.selectRunningModelByChampionVersion(championVersionId, current);
        if (experiment == null || assignmentKey == null || StringUtils.isBlank(assignmentKey.toString())) {
            return championVersionId;
        }
        if (!scopeMatches(experiment, productId, channel, customerGroup)) {
            return championVersionId;
        }
        BigDecimal rate = experiment.getTrafficRate();
        if (rate == null || rate.signum() <= 0) {
            return championVersionId;
        }
        if (rate.compareTo(BigDecimal.valueOf(100)) >= 0) {
            return experiment.getChallengerVersionId();
        }
        int threshold = rate.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.DOWN).intValue();
        return bucket(experiment.getExperimentId() + ":" + assignmentKey) < threshold
            ? experiment.getChallengerVersionId() : championVersionId;
    }

    public ModelChallengerEvaluation recordEvaluation(Long experimentId, LocalDateTime evaluationTime) {
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!"RUNNING".equals(experiment.getExperimentStatus())) {
            throw new ServiceException("仅运行中的模型挑战者实验可以记录评价");
        }
        LocalDateTime current = evaluationTime == null ? LocalDateTime.now() : evaluationTime;
        ModelChallengerEvaluation evaluation = evaluate(experiment, current);
        experiment.setSampleCount(evaluation.champion().callCount() + evaluation.challenger().callCount());
        experiment.setMatureSampleCount(evaluation.champion().matureCount()
            + evaluation.challenger().matureCount());
        experiment.setResultSummary(jsonMapper.writeValueAsString(summary(evaluation, current)));
        LocalDateTime observationEnd = experiment.getStartTime().plusDays(experiment.getObservationDays());
        if (!evaluation.passed() && !current.isBefore(observationEnd)
            && experiment.getMatureSampleCount() != null && experiment.getMatureSampleCount() > 0) {
            experiment.setExperimentStatus("PAUSED");
            experiment.setRemark("挑战者成熟表现未达标，自动暂停挑战者流量并回落冠军");
        }
        experiment.setUpdateTime(current);
        updateExperiment(experiment);
        return evaluation;
    }

    public RiskExperimentVo requestPromotion(Long experimentId, LocalDateTime evaluationTime) {
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!"RUNNING".equals(experiment.getExperimentStatus())) {
            throw new ServiceException("仅运行中的模型挑战者实验可以申请晋级");
        }
        LocalDateTime current = evaluationTime == null ? LocalDateTime.now() : evaluationTime;
        ModelChallengerEvaluation evaluation = evaluate(experiment, current);
        if (!evaluation.passed()) {
            throw new ServiceException("模型挑战者尚未满足全部晋级条件: " + String.join("；", evaluation.reasons()));
        }
        experiment.setSampleCount(evaluation.champion().callCount() + evaluation.challenger().callCount());
        experiment.setMatureSampleCount(evaluation.champion().matureCount()
            + evaluation.challenger().matureCount());
        experiment.setResultSummary(jsonMapper.writeValueAsString(summary(evaluation, current)));
        experiment.setExperimentStatus("PENDING_APPROVAL");
        experiment.setUpdateTime(current);
        updateExperiment(experiment);
        return toVo(experiment);
    }

    @Transactional(rollbackFor = Exception.class)
    public RiskExperimentVo approvePromotion(Long experimentId, String approver, String opinion,
                                             LocalDateTime evaluationTime) {
        if (StringUtils.isBlank(approver)) {
            throw new ServiceException("模型晋级审批人不能为空");
        }
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!"PENDING_APPROVAL".equals(experiment.getExperimentStatus())) {
            throw new ServiceException("仅待晋级审批的模型挑战者实验可以审批");
        }
        LocalDateTime current = evaluationTime == null ? LocalDateTime.now() : evaluationTime;
        ModelChallengerEvaluation evaluation = evaluate(experiment, current);
        if (!evaluation.passed()) {
            throw new ServiceException("模型晋级条件已不满足，禁止审批: " + String.join("；", evaluation.reasons()));
        }
        RiskModel model = requireModel(experiment.getChampionId());
        if (!Objects.equals(model.getChampionVersionId(), experiment.getChampionVersionId())) {
            throw new ServiceException("模型当前冠军已变化，禁止使用过期实验替换冠军");
        }
        assertLoadable(experiment.getChallengerVersionId());
        RiskModelVersion championVersion = requireVersion(experiment.getChampionVersionId());
        RiskModelVersion challengerVersion = requireVersion(experiment.getChallengerVersionId());
        championVersion.setVersionStatus("STANDBY");
        challengerVersion.setVersionStatus("DEPLOYED");
        challengerVersion.setDeployedTime(current);
        model.setChampionVersionId(challengerVersion.getModelVersionId());
        model.setCurrentVersion(challengerVersion.getVersionNo());
        model.setModelStatus("DEPLOYED");
        if (modelVersionMapper.updateById(championVersion) <= 0
            || modelVersionMapper.updateById(challengerVersion) <= 0 || modelMapper.updateById(model) <= 0) {
            throw new ServiceException("模型挑战者晋级状态保存失败");
        }
        Map<String, Object> promotion = new LinkedHashMap<>();
        promotion.put("action", "PROMOTED");
        promotion.put("previousChampionVersionId", championVersion.getModelVersionId());
        promotion.put("newChampionVersionId", challengerVersion.getModelVersionId());
        promotion.put("approver", approver.trim());
        promotion.put("opinion", opinion == null ? "" : opinion.trim());
        promotion.put("time", current.toString());
        experiment.setResultSummary(appendEvidence(experiment.getResultSummary(), "promotion", promotion));
        experiment.setExperimentStatus("PROMOTED");
        experiment.setPromotionApprover(approver.trim());
        experiment.setPromotionOpinion(opinion == null ? "" : opinion.trim());
        experiment.setPromotionTime(current);
        experiment.setUpdateTime(current);
        updateExperiment(experiment);
        advanceEpoch("model-challenger-promoted:" + experimentId);
        return toVo(experiment);
    }

    /**
     * 退出挑战者：若已晋级则把当前冠军回落到原冠军，挑战者退回备用版本；未晋级则停止分流。
     */
    @Transactional(rollbackFor = Exception.class)
    public RiskExperimentVo exit(Long experimentId, String operator, String reason, LocalDateTime exitTime) {
        if (StringUtils.isBlank(operator) || StringUtils.isBlank(reason)) {
            throw new ServiceException("退出操作人和退出原因不能为空");
        }
        RiskExperiment experiment = requireExperiment(experimentId);
        if ("TERMINATED".equals(experiment.getExperimentStatus())) {
            return toVo(experiment);
        }
        LocalDateTime current = exitTime == null ? LocalDateTime.now() : exitTime;
        Long restoredChampionVersionId = experiment.getChampionVersionId();
        boolean onlineStatusChanged = false;
        if ("PROMOTED".equals(experiment.getExperimentStatus())) {
            RiskModel model = requireModel(experiment.getChampionId());
            if (!Objects.equals(model.getChampionVersionId(), experiment.getChallengerVersionId())) {
                throw new ServiceException("模型当前冠军已变化，禁止使用过期实验回退");
            }
            RiskModelVersion champion = requireVersion(experiment.getChampionVersionId());
            RiskModelVersion challenger = requireVersion(experiment.getChallengerVersionId());
            if ("RETIRED".equals(champion.getVersionStatus())
                || !"APPROVED".equalsIgnoreCase(champion.getApprovalStatus())) {
                throw new ServiceException("原冠军版本已退役或未批准，无法回落");
            }
            champion.setVersionStatus("DEPLOYED");
            challenger.setVersionStatus("STANDBY");
            model.setChampionVersionId(champion.getModelVersionId());
            model.setCurrentVersion(champion.getVersionNo());
            model.setModelStatus("DEPLOYED");
            if (modelVersionMapper.updateById(champion) <= 0
                || modelVersionMapper.updateById(challenger) <= 0 || modelMapper.updateById(model) <= 0) {
                throw new ServiceException("模型挑战者退出回退状态保存失败");
            }
            restoredChampionVersionId = champion.getModelVersionId();
            onlineStatusChanged = true;
        }
        Map<String, Object> exit = new LinkedHashMap<>();
        exit.put("action", "EXIT");
        exit.put("restoredChampionVersionId", restoredChampionVersionId);
        exit.put("exitedChallengerVersionId", experiment.getChallengerVersionId());
        exit.put("operator", operator.trim());
        exit.put("reason", reason.trim());
        exit.put("time", current.toString());
        experiment.setResultSummary(appendEvidence(experiment.getResultSummary(), "exit", exit));
        experiment.setExperimentStatus("TERMINATED");
        experiment.setRemark(appendRemark(experiment.getRemark(),
            "EXIT by " + operator.trim() + ": " + reason.trim()));
        experiment.setUpdateTime(current);
        updateExperiment(experiment);
        if (onlineStatusChanged) {
            advanceEpoch("model-challenger-exited:" + experimentId);
        }
        return toVo(experiment);
    }

    private void advanceEpoch(String reason) {
        if (decisionArtifactCache != null) {
            decisionArtifactCache.advanceEpoch(reason);
        }
    }

    public List<RiskExperimentVo> listExperiments(String sceneCode, String experimentStatus) {
        var wrapper = Wrappers.<RiskExperiment>lambdaQuery()
            .eq(RiskExperiment::getSubjectType, "MODEL")
            .eq(StringUtils.isNotBlank(sceneCode), RiskExperiment::getSceneCode, sceneCode)
            .eq(StringUtils.isNotBlank(experimentStatus), RiskExperiment::getExperimentStatus, experimentStatus)
            .orderByDesc(RiskExperiment::getCreateTime);
        return experimentMapper.selectVoList(wrapper);
    }

    public RiskExperimentVo queryExperiment(Long experimentId) {
        return toVo(requireExperiment(experimentId));
    }

    private ModelChallengerEvaluation evaluate(RiskExperiment experiment, LocalDateTime evaluationTime) {
        LocalDateTime start = experiment.getStartTime();
        LocalDateTime end = experiment.getEndTime() != null && experiment.getEndTime().isBefore(evaluationTime)
            ? experiment.getEndTime() : evaluationTime;
        if (end.isBefore(start)) {
            end = start;
        }
        List<ModelPerformanceObservation> championObservations = observationCollector.collect(
            experiment.getChampionVersionId(), start, end);
        List<ModelPerformanceObservation> challengerObservations = observationCollector.collect(
            experiment.getChallengerVersionId(), start, end);
        ModelChallengerArmMetrics champion = armMetrics("CHAMPION", experiment.getChampionVersionId(),
            championObservations);
        ModelChallengerArmMetrics challenger = armMetrics("CHALLENGER", experiment.getChallengerVersionId(),
            challengerObservations);
        Map<String, BigDecimal> metrics = new LinkedHashMap<>();
        putIfPresent(metrics, "championBadRate", champion.badRate());
        putIfPresent(metrics, "challengerBadRate", challenger.badRate());
        putIfPresent(metrics, "championAuc", champion.auc());
        putIfPresent(metrics, "challengerAuc", challenger.auc());
        putIfPresent(metrics, "championKs", champion.ks());
        putIfPresent(metrics, "challengerKs", challenger.ks());
        if (champion.badRate() != null && challenger.badRate() != null) {
            metrics.put("badRateDelta", challenger.badRate().subtract(champion.badRate()));
        }
        if (champion.auc() != null && challenger.auc() != null) {
            metrics.put("aucDelta", challenger.auc().subtract(champion.auc()));
        }
        if (champion.ks() != null && challenger.ks() != null) {
            metrics.put("ksDelta", challenger.ks().subtract(champion.ks()));
        }
        metrics.put("championMatureSamples", BigDecimal.valueOf(champion.matureCount()));
        metrics.put("challengerMatureSamples", BigDecimal.valueOf(challenger.matureCount()));
        long totalSamples = champion.callCount() + challenger.callCount();
        long minMature = Math.min(champion.matureCount(), challenger.matureCount());
        ExperimentEvaluationResult gateResult = promotionGate.evaluate(experiment.getMetricDefinitionJson(),
            start, experiment.getObservationDays(), evaluationTime, totalSamples, minMature, metrics);
        return new ModelChallengerEvaluation(experiment.getExperimentId(), gateResult.passed(),
            gateResult.reasons(), champion, challenger, gateResult.metrics());
    }

    private ModelChallengerArmMetrics armMetrics(String arm, Long versionId,
                                                List<ModelPerformanceObservation> observations) {
        List<ModelPerformanceObservation> mature = new ArrayList<>();
        long good = 0;
        long bad = 0;
        for (ModelPerformanceObservation observation : observations) {
            if (observation == null || observation.score() == null
                || !"MATURE".equals(observation.labelStatus()) || observation.rejectInference()) {
                continue;
            }
            if ("BAD".equals(observation.labelType())) {
                bad++;
                mature.add(observation);
            } else if ("GOOD".equals(observation.labelType())) {
                good++;
                mature.add(observation);
            }
        }
        BigDecimal badRate = mature.isEmpty() ? null : BigDecimal.valueOf(bad)
            .divide(BigDecimal.valueOf(mature.size()), 6, RoundingMode.HALF_UP);
        BigDecimal auc = bad > 0 && good > 0 ? decimal(auc(mature, bad, good)) : null;
        BigDecimal ks = bad > 0 && good > 0 ? decimal(ks(mature, bad, good)) : null;
        return new ModelChallengerArmMetrics(arm, versionId, observations.size(), mature.size(), good, bad,
            badRate, auc, ks);
    }

    private void putIfPresent(Map<String, BigDecimal> metrics, String key, BigDecimal value) {
        if (value != null) {
            metrics.put(key, value);
        }
    }

    private BigDecimal auc(List<ModelPerformanceObservation> mature, long badCount, long goodCount) {
        List<ModelPerformanceObservation> sorted = mature.stream()
            .sorted(Comparator.comparing(ModelPerformanceObservation::score)).toList();
        double badRankSum = 0;
        int index = 0;
        while (index < sorted.size()) {
            int end = index + 1;
            while (end < sorted.size() && sorted.get(index).score().compareTo(sorted.get(end).score()) == 0) {
                end++;
            }
            double averageRank = (index + 1.0 + end) / 2.0;
            for (int current = index; current < end; current++) {
                if ("BAD".equals(sorted.get(current).labelType())) {
                    badRankSum += averageRank;
                }
            }
            index = end;
        }
        return BigDecimal.valueOf((badRankSum - badCount * (badCount + 1.0) / 2.0) / (badCount * (double) goodCount));
    }

    private BigDecimal ks(List<ModelPerformanceObservation> mature, long badCount, long goodCount) {
        List<ModelPerformanceObservation> sorted = mature.stream()
            .sorted(Comparator.comparing(ModelPerformanceObservation::score)).toList();
        double cumulativeBad = 0;
        double cumulativeGood = 0;
        double maximum = 0;
        int index = 0;
        while (index < sorted.size()) {
            int end = index + 1;
            while (end < sorted.size() && sorted.get(index).score().compareTo(sorted.get(end).score()) == 0) {
                end++;
            }
            for (int current = index; current < end; current++) {
                if ("BAD".equals(sorted.get(current).labelType())) {
                    cumulativeBad += 1.0 / badCount;
                } else {
                    cumulativeGood += 1.0 / goodCount;
                }
            }
            maximum = Math.max(maximum, Math.abs(cumulativeBad - cumulativeGood));
            index = end;
        }
        return BigDecimal.valueOf(maximum);
    }

    private BigDecimal decimal(BigDecimal value) {
        return value.setScale(6, RoundingMode.HALF_UP);
    }

    private boolean scopeMatches(RiskExperiment experiment, Long productId, String channel, String customerGroup) {
        if (experiment.getProductId() != null && !Objects.equals(experiment.getProductId(), productId)) {
            return false;
        }
        if (StringUtils.isNotBlank(experiment.getChannel())
            && (StringUtils.isBlank(channel) || !experiment.getChannel().trim().equalsIgnoreCase(channel.trim()))) {
            return false;
        }
        if (StringUtils.isNotBlank(experiment.getCustomerGroup())
            && (StringUtils.isBlank(customerGroup)
            || !experiment.getCustomerGroup().trim().equalsIgnoreCase(customerGroup.trim()))) {
            return false;
        }
        return true;
    }

    private int bucket(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            long number = 0;
            for (int index = 0; index < 8; index++) {
                number = (number << 8) | (digest[index] & 0xffL);
            }
            return (int) Math.floorMod(number, 10000L);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 不可用", exception);
        }
    }

    private void validateExperiment(RiskExperiment experiment) {
        if (StringUtils.isBlank(experiment.getExperimentCode())
            || StringUtils.isBlank(experiment.getExperimentName())
            || StringUtils.isBlank(experiment.getSceneCode())) {
            throw new ServiceException("模型挑战者实验编码、名称和场景不能为空");
        }
        if (!Objects.equals(experiment.getChampionId(), experiment.getChallengerId())) {
            throw new ServiceException("模型实验的冠军和挑战者必须属于同一模型主档");
        }
        if (Objects.equals(experiment.getChampionVersionId(), experiment.getChallengerVersionId())) {
            throw new ServiceException("模型冠军和挑战者版本不能相同");
        }
        RiskModel model = requireModel(experiment.getChampionId());
        if (!Objects.equals(model.getChampionVersionId(), experiment.getChampionVersionId())) {
            throw new ServiceException("模型实验冠军必须为当前冠军版本");
        }
        if (StringUtils.isNotBlank(model.getSceneCode())
            && !model.getSceneCode().equals(experiment.getSceneCode())) {
            throw new ServiceException("模型实验场景与模型主档不一致");
        }
        RiskModelVersion champion = requireVersion(experiment.getChampionVersionId());
        RiskModelVersion challenger = requireVersion(experiment.getChallengerVersionId());
        if (!Objects.equals(champion.getModelId(), model.getModelId())
            || !Objects.equals(challenger.getModelId(), model.getModelId())) {
            throw new ServiceException("模型实验版本不属于指定模型");
        }
        assertApprovedLoadable(champion, true);
        assertApprovedLoadable(challenger, false);
        if (experiment.getTrafficRate() == null || experiment.getTrafficRate().signum() <= 0
            || experiment.getTrafficRate().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ServiceException("模型挑战者流量比例必须大于0且不超过100");
        }
        if (experiment.getStartTime() == null || experiment.getObservationDays() == null
            || experiment.getObservationDays() < 1) {
            throw new ServiceException("模型实验开始时间和观察期不能为空");
        }
        if (experiment.getEndTime() != null && !experiment.getEndTime().isAfter(experiment.getStartTime())) {
            throw new ServiceException("模型实验结束时间必须晚于开始时间");
        }
        validateGateDefinition(experiment);
    }

    private void validateGateDefinition(RiskExperiment experiment) {
        try {
            Map<String, Object> definition = jsonMapper.readValue(experiment.getMetricDefinitionJson(),
                new TypeReference<>() {
                });
            if (definition == null || !(definition.get("metrics") instanceof Map<?, ?> metricMap)
                || metricMap.isEmpty()) {
                throw new ServiceException("模型实验晋级条件必须声明metrics");
            }
            Map<String, BigDecimal> dummy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : metricMap.entrySet()) {
                if (!(entry.getValue() instanceof Map<?, ?> range)) {
                    throw new ServiceException("模型实验指标上下界必须为JSON对象");
                }
                Object value = range.get("min") != null ? range.get("min") : range.get("max");
                if (value == null) {
                    throw new ServiceException("模型实验指标必须声明min或max: " + entry.getKey());
                }
                dummy.put(entry.getKey().toString(), new BigDecimal(value.toString()));
            }
            ExperimentEvaluationResult check = promotionGate.evaluate(experiment.getMetricDefinitionJson(),
                experiment.getStartTime(), experiment.getObservationDays(),
                experiment.getStartTime().plusDays(experiment.getObservationDays()), Long.MAX_VALUE,
                Long.MAX_VALUE, dummy);
            if (!check.passed()) {
                throw new ServiceException("模型实验晋级指标上下界不合法: " + String.join("；", check.reasons()));
            }
        } catch (ServiceException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ServiceException("模型实验晋级条件JSON不合法", exception);
        }
    }

    private void assertApprovedLoadable(RiskModelVersion version, boolean champion) {
        if (!"APPROVED".equalsIgnoreCase(version.getApprovalStatus())
            || !ONLINE_APPROVED_STATUSES.contains(version.getVersionStatus() == null ? ""
            : version.getVersionStatus().toUpperCase(Locale.ROOT))) {
            throw new ServiceException((champion ? "冠军" : "挑战者") + "模型版本未批准或不可在线: "
                + version.getModelVersionId());
        }
    }

    private void assertLoadable(Long modelVersionId) {
        if (modelVersionService.loadOnline(modelVersionId) == null) {
            throw new ServiceException("模型版本在线门禁校验失败: " + modelVersionId);
        }
    }

    private RiskExperiment requireExperiment(Long experimentId) {
        RiskExperiment experiment = experimentId == null ? null : experimentMapper.selectById(experimentId);
        if (experiment == null) {
            throw new ServiceException("模型挑战者实验不存在: " + experimentId);
        }
        if (!"MODEL".equalsIgnoreCase(experiment.getSubjectType())) {
            throw new ServiceException("该实验不是模型挑战者实验: " + experimentId);
        }
        return experiment;
    }

    private RiskModel requireModel(Long modelId) {
        RiskModel model = modelId == null ? null : modelMapper.selectById(modelId);
        if (model == null) {
            throw new ServiceException("模型主档不存在: " + modelId);
        }
        return model;
    }

    private RiskModelVersion requireVersion(Long modelVersionId) {
        RiskModelVersion version = modelVersionId == null ? null : modelVersionMapper.selectById(modelVersionId);
        if (version == null) {
            throw new ServiceException("模型版本不存在: " + modelVersionId);
        }
        return version;
    }

    private void updateExperiment(RiskExperiment experiment) {
        if (experimentMapper.updateById(experiment) <= 0) {
            throw new ServiceException("模型挑战者实验状态保存失败: " + experiment.getExperimentId());
        }
    }

    private Map<String, Object> summary(ModelChallengerEvaluation evaluation, LocalDateTime evaluatedTime) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("evaluatedTime", evaluatedTime.toString());
        summary.put("passed", evaluation.passed());
        summary.put("reasons", evaluation.reasons());
        summary.put("metrics", evaluation.metrics());
        summary.put("champion", evaluation.champion());
        summary.put("challenger", evaluation.challenger());
        return summary;
    }

    private String appendEvidence(String existing, String key, Map<String, Object> evidence) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("previousSummary", existing);
        summary.put(key, evidence);
        return jsonMapper.writeValueAsString(summary);
    }

    private String appendRemark(String remark, String trace) {
        String combined = StringUtils.isBlank(remark) ? trace : remark + " | " + trace;
        return combined.length() <= 500 ? combined : combined.substring(combined.length() - 500);
    }

    private RiskExperimentVo toVo(RiskExperiment experiment) {
        return MapstructUtils.convert(experiment, RiskExperimentVo.class);
    }
}
