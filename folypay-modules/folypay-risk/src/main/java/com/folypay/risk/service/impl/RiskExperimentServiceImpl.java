package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.json.utils.JsonUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.strategy.ExperimentEvaluationResult;
import com.folypay.risk.core.strategy.ExperimentPromotionGate;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.bo.RiskExperimentBo;
import com.folypay.risk.domain.bo.RiskExperimentEvaluationBo;
import com.folypay.risk.domain.vo.RiskExperimentVo;
import com.folypay.risk.mapper.RiskExperimentMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.IRiskExperimentService;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.IRiskStrategyVersionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 风险策略冠军挑战者实验服务实现；不存在自动晋级入口。
 */
@Service
@RequiredArgsConstructor
public class RiskExperimentServiceImpl extends ServiceImpl<RiskExperimentMapper, RiskExperiment>
    implements IRiskExperimentService {

    private static final Set<String> EDITABLE_STATUSES = Set.of("DRAFT", "REJECTED");
    private final RiskExperimentMapper experimentMapper;
    private final RiskStrategyMapper strategyMapper;
    private final RiskStrategyVersionMapper strategyVersionMapper;
    private final IRiskStrategyVersionService strategyVersionService;
    private final IRiskStrategyReleaseService strategyReleaseService;
    private final ExperimentPromotionGate promotionGate;
    private final StrategyReleaseSelector releaseSelector;

    @Autowired(required = false)
    private RiskDecisionArtifactCache decisionArtifactCache;

    @Override
    public RiskExperimentVo queryById(Long experimentId) {
        return experimentMapper.selectVoById(experimentId);
    }

    @Override
    public PageResult<RiskExperimentVo> queryPageList(RiskExperimentBo bo, PageQuery pageQuery) {
        Page<RiskExperimentVo> result = experimentMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskExperimentVo> queryList(RiskExperimentBo bo) {
        return experimentMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<RiskExperiment> buildQueryWrapper(RiskExperimentBo bo) {
        return QueryBuilder.lambda(RiskExperiment.class)
            .eqIfText(RiskExperiment::getExperimentCode, bo.getExperimentCode())
            .likeIfText(RiskExperiment::getExperimentName, bo.getExperimentName())
            .eqIfText(RiskExperiment::getSceneCode, bo.getSceneCode())
            .eqIfPresent(RiskExperiment::getChampionId, bo.getChampionId())
            .eqIfPresent(RiskExperiment::getChallengerId, bo.getChallengerId())
            .eqIfText(RiskExperiment::getExperimentStatus, bo.getExperimentStatus())
            .orderByDesc(RiskExperiment::getCreateTime)
            .orderByDesc(RiskExperiment::getExperimentId)
            .build();
    }

    @Override
    public RiskExperimentVo createExperiment(RiskExperimentBo bo) {
        RiskExperiment experiment = MapstructUtils.convert(bo, RiskExperiment.class);
        experiment.setExperimentId(IdWorker.getId());
        experiment.setSubjectType("STRATEGY");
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
                throw new ServiceException("实验保存失败");
            }
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("实验编码已存在: " + experiment.getExperimentCode(), exception);
        }
        bo.setExperimentId(experiment.getExperimentId());
        return MapstructUtils.convert(experiment, RiskExperimentVo.class);
    }

    @Override
    public RiskExperimentVo updateExperiment(RiskExperimentBo bo) {
        RiskExperiment existing = requireExperiment(bo.getExperimentId());
        if (!EDITABLE_STATUSES.contains(existing.getExperimentStatus())) {
            throw new ServiceException("运行中或已审批实验不可修改");
        }
        RiskExperiment update = MapstructUtils.convert(bo, RiskExperiment.class);
        update.setExperimentId(existing.getExperimentId());
        update.setSubjectType("STRATEGY");
        if (!Objects.equals(existing.getExperimentCode(), update.getExperimentCode())) {
            throw new ServiceException("实验编码不可修改");
        }
        validateExperiment(update);
        update.setExperimentStatus("DRAFT");
        update.setSampleCount(0L);
        update.setMatureSampleCount(0L);
        update.setResultSummary("");
        update.setPromotionApprover("");
        update.setPromotionOpinion("");
        update.setPromotionTime(null);
        experimentMapper.updateById(update);
        return MapstructUtils.convert(update, RiskExperimentVo.class);
    }

    private void validateExperiment(RiskExperiment experiment) {
        if (experiment == null || StringUtils.isBlank(experiment.getExperimentCode())
            || StringUtils.isBlank(experiment.getExperimentName()) || StringUtils.isBlank(experiment.getSceneCode())) {
            throw new ServiceException("实验编码、名称和场景不能为空");
        }
        if (!Objects.equals(experiment.getChampionId(), experiment.getChallengerId())) {
            throw new ServiceException("策略实验的冠军和挑战者必须属于同一策略主档");
        }
        if (Objects.equals(experiment.getChampionVersionId(), experiment.getChallengerVersionId())) {
            throw new ServiceException("冠军和挑战者版本不能相同");
        }
        RiskStrategy strategy = requireStrategy(experiment.getChampionId());
        if (!strategy.getSceneCode().equals(experiment.getSceneCode())) {
            throw new ServiceException("实验场景与策略主档不一致");
        }
        RiskStrategyVersion champion = requireVersion(experiment.getChampionVersionId());
        RiskStrategyVersion challenger = requireVersion(experiment.getChallengerVersionId());
        if (!Objects.equals(champion.getStrategyId(), strategy.getStrategyId())
            || !Objects.equals(challenger.getStrategyId(), strategy.getStrategyId())) {
            throw new ServiceException("实验版本不属于指定策略");
        }
        strategyVersionService.assertPublishable(champion.getStrategyVersionId(), true);
        strategyVersionService.assertPublishable(challenger.getStrategyVersionId(), false);
        if (experiment.getTrafficRate() == null || experiment.getTrafficRate().signum() <= 0
            || experiment.getTrafficRate().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ServiceException("挑战者流量比例必须大于0且不超过100");
        }
        if (experiment.getStartTime() == null || experiment.getObservationDays() == null
            || experiment.getObservationDays() < 1) {
            throw new ServiceException("实验开始时间和观察期不能为空");
        }
        if (experiment.getEndTime() != null && !experiment.getEndTime().isAfter(experiment.getStartTime())) {
            throw new ServiceException("实验结束时间必须晚于开始时间");
        }
        ExperimentEvaluationResult definitionCheck = promotionGate.evaluate(experiment.getMetricDefinitionJson(),
            experiment.getStartTime(), experiment.getObservationDays(),
            experiment.getStartTime().plusDays(experiment.getObservationDays()), Long.MAX_VALUE, Long.MAX_VALUE,
            requiredMetrics(experiment.getMetricDefinitionJson()));
        if (!definitionCheck.passed()) {
            throw new ServiceException("实验晋级指标上下界不合法: " + String.join("；", definitionCheck.reasons()));
        }
    }

    private Map<String, BigDecimal> requiredMetrics(String metricDefinitionJson) {
        Map<String, Object> definition = JsonUtils.parseMap(metricDefinitionJson);
        if (definition == null) {
            throw new ServiceException("实验晋级条件必须为JSON对象");
        }
        Object metrics = definition.get("metrics");
        if (!(metrics instanceof Map<?, ?> metricMap) || metricMap.isEmpty()) {
            throw new ServiceException("实验晋级条件必须声明至少一个指标");
        }
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : metricMap.entrySet()) {
            if (!(entry.getValue() instanceof Map<?, ?> range)) {
                throw new ServiceException("实验指标上下界必须为JSON对象");
            }
            Object value = range.get("min") != null ? range.get("min") : range.get("max");
            if (value == null) {
                throw new ServiceException("实验指标必须声明min或max: " + entry.getKey());
            }
            result.put(entry.getKey().toString(), new BigDecimal(value.toString()));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskExperimentVo start(Long experimentId) {
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!EDITABLE_STATUSES.contains(experiment.getExperimentStatus())) {
            throw new ServiceException("仅草稿或被拒绝实验可以启动");
        }
        if (experiment.getEndTime() != null && !LocalDateTime.now().isBefore(experiment.getEndTime())) {
            throw new ServiceException("实验已结束，不能启动");
        }
        strategyVersionService.assertPublishable(experiment.getChampionVersionId(), true);
        strategyVersionService.assertPublishable(experiment.getChallengerVersionId(), false);
        experiment.setExperimentStatus("RUNNING");
        experimentMapper.updateById(experiment);
        advanceEpoch("strategy-experiment-started:" + experimentId);
        return MapstructUtils.convert(experiment, RiskExperimentVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskExperimentVo pause(Long experimentId) {
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!"RUNNING".equals(experiment.getExperimentStatus())) {
            throw new ServiceException("仅运行中实验可以暂停");
        }
        experiment.setExperimentStatus("PAUSED");
        experimentMapper.updateById(experiment);
        advanceEpoch("strategy-experiment-paused:" + experimentId);
        return MapstructUtils.convert(experiment, RiskExperimentVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExperimentEvaluationResult recordEvaluation(Long experimentId, RiskExperimentEvaluationBo bo) {
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!"RUNNING".equals(experiment.getExperimentStatus())) {
            throw new ServiceException("仅运行中实验可以记录评价");
        }
        ExperimentEvaluationResult result = evaluate(experiment, bo, LocalDateTime.now());
        experiment.setSampleCount(bo.getSampleCount());
        experiment.setMatureSampleCount(bo.getMatureSampleCount());
        experiment.setResultSummary(JsonUtils.toJsonString(result));
        LocalDateTime evaluationTime = LocalDateTime.now();
        boolean observationEnded = !experiment.getStartTime().plusDays(experiment.getObservationDays())
            .isAfter(evaluationTime);
        boolean paused = false;
        if (!result.passed() && observationEnded && bo.getMatureSampleCount() != null
            && bo.getMatureSampleCount() > 0) {
            experiment.setExperimentStatus("PAUSED");
            experiment.setRemark("挑战者评价指标未达标，自动暂停挑战者流量并回落冠军");
            paused = true;
        }
        experimentMapper.updateById(experiment);
        if (paused) {
            advanceEpoch("strategy-experiment-auto-paused:" + experimentId);
        }
        return result;
    }

    private ExperimentEvaluationResult evaluate(RiskExperiment experiment, RiskExperimentEvaluationBo bo,
                                                LocalDateTime evaluationTime) {
        return promotionGate.evaluate(experiment.getMetricDefinitionJson(), experiment.getStartTime(),
            experiment.getObservationDays(), evaluationTime, bo.getSampleCount(), bo.getMatureSampleCount(),
            bo.getMetrics());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskExperimentVo requestPromotion(Long experimentId) {
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!"RUNNING".equals(experiment.getExperimentStatus())) {
            throw new ServiceException("仅运行中实验可以申请晋级");
        }
        ExperimentEvaluationResult result = evaluateStored(experiment);
        if (!result.passed()) {
            throw new ServiceException("实验尚未满足全部晋级条件: " + String.join("；", result.reasons()));
        }
        experiment.setExperimentStatus("PENDING_APPROVAL");
        experimentMapper.updateById(experiment);
        advanceEpoch("strategy-experiment-promotion-requested:" + experimentId);
        return MapstructUtils.convert(experiment, RiskExperimentVo.class);
    }

    private ExperimentEvaluationResult evaluateStored(RiskExperiment experiment) {
        if (StringUtils.isBlank(experiment.getResultSummary())) {
            throw new ServiceException("尚未记录成熟样本评价");
        }
        Map<String, Object> summary = JsonUtils.parseMap(experiment.getResultSummary());
        Object metricValues = summary.get("metrics");
        if (!(metricValues instanceof Map<?, ?> metricMap)) {
            throw new ServiceException("实验评价结果缺少指标");
        }
        Map<String, BigDecimal> metrics = new LinkedHashMap<>();
        metricMap.forEach((key, value) -> metrics.put(key.toString(), new BigDecimal(value.toString())));
        RiskExperimentEvaluationBo bo = new RiskExperimentEvaluationBo();
        bo.setSampleCount(experiment.getSampleCount());
        bo.setMatureSampleCount(experiment.getMatureSampleCount());
        bo.setMetrics(metrics);
        return evaluate(experiment, bo, LocalDateTime.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskExperimentVo approvePromotion(Long experimentId, String approver, String opinion) {
        if (StringUtils.isBlank(approver)) {
            throw new ServiceException("晋级审批人不能为空");
        }
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!"PENDING_APPROVAL".equals(experiment.getExperimentStatus())) {
            throw new ServiceException("仅待晋级审批实验可以审批");
        }
        if (!evaluateStored(experiment).passed()) {
            throw new ServiceException("实验晋级条件已不满足，禁止审批");
        }
        assertChampionUnchanged(experiment);
        strategyReleaseService.promoteChallenger(experiment, approver, opinion);
        experiment.setExperimentStatus("PROMOTED");
        experiment.setPromotionApprover(approver.trim());
        experiment.setPromotionOpinion(opinion == null ? "" : opinion);
        experiment.setPromotionTime(LocalDateTime.now());
        experimentMapper.updateById(experiment);
        advanceEpoch("strategy-experiment-promoted:" + experimentId);
        return MapstructUtils.convert(experiment, RiskExperimentVo.class);
    }

    private void assertChampionUnchanged(RiskExperiment experiment) {
        RiskStrategy strategy = requireStrategy(experiment.getChampionId());
        RiskStrategyVersion champion = requireVersion(experiment.getChampionVersionId());
        if (!Objects.equals(strategy.getCurrentVersion(), champion.getVersionNo())
            || strategy.getCurrentReleaseId() == null) {
            throw new ServiceException("实验冠军已变化，禁止使用过期待批实验替换当前冠军");
        }
    }

    @Override
    public RiskExperimentVo rejectPromotion(Long experimentId, String approver, String opinion) {
        if (StringUtils.isBlank(approver)) {
            throw new ServiceException("晋级审批人不能为空");
        }
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!"PENDING_APPROVAL".equals(experiment.getExperimentStatus())) {
            throw new ServiceException("仅待晋级审批实验可以驳回");
        }
        experiment.setExperimentStatus("REJECTED");
        experiment.setPromotionApprover(approver.trim());
        experiment.setPromotionOpinion(opinion == null ? "" : opinion);
        experiment.setPromotionTime(LocalDateTime.now());
        experimentMapper.updateById(experiment);
        return MapstructUtils.convert(experiment, RiskExperimentVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskExperimentVo terminate(Long experimentId, String operator, String reason) {
        if (StringUtils.isBlank(operator)) {
            throw new ServiceException("终止操作人不能为空");
        }
        RiskExperiment experiment = requireExperiment(experimentId);
        if ("PROMOTED".equals(experiment.getExperimentStatus())) {
            throw new ServiceException("已晋级实验不能直接终止，请使用回滚发布");
        }
        if ("TERMINATED".equals(experiment.getExperimentStatus())) {
            return MapstructUtils.convert(experiment, RiskExperimentVo.class);
        }
        experiment.setExperimentStatus("TERMINATED");
        experiment.setResultSummary(appendTermination(experiment.getResultSummary(), operator, reason));
        experiment.setRemark("终止操作人: " + operator.trim() + "；原因: " + (reason == null ? "" : reason));
        experimentMapper.updateById(experiment);
        advanceEpoch("strategy-experiment-terminated:" + experimentId);
        return MapstructUtils.convert(experiment, RiskExperimentVo.class);
    }

    private void advanceEpoch(String reason) {
        if (decisionArtifactCache != null) {
            decisionArtifactCache.advanceEpoch(reason);
        }
    }

    private String appendTermination(String summary, String operator, String reason) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (StringUtils.isNotBlank(summary)) {
            try {
                Map<String, Object> parsed = JsonUtils.parseMap(summary);
                if (parsed != null) {
                    result.putAll(parsed);
                }
            } catch (RuntimeException ignored) {
                result.put("previousSummary", summary);
            }
        }
        result.put("terminated", true);
        result.put("terminatedBy", operator.trim());
        result.put("terminationReason", reason == null ? "" : reason);
        return JsonUtils.toJsonString(result);
    }

    @Override
    public boolean isChallenger(Long experimentId, StrategyRouteContext context) {
        RiskExperiment experiment = requireExperiment(experimentId);
        if (!"RUNNING".equals(experiment.getExperimentStatus())
            || !experiment.getSceneCode().equals(context.sceneCode())
            || context.decisionTime().isBefore(experiment.getStartTime())
            || (experiment.getEndTime() != null && !context.decisionTime().isBefore(experiment.getEndTime()))) {
            return false;
        }
        return releaseSelector.matchesScopeAndTraffic(experimentId, experiment.getProductId(),
            experiment.getChannel(), experiment.getCustomerGroup(), experiment.getTrafficRate(), context);
    }

    private RiskExperiment requireExperiment(Long experimentId) {
        RiskExperiment experiment = experimentId == null ? null : experimentMapper.selectById(experimentId);
        if (experiment == null) {
            throw new ServiceException("实验不存在: " + experimentId);
        }
        return experiment;
    }

    private RiskStrategy requireStrategy(Long strategyId) {
        RiskStrategy strategy = strategyId == null ? null : strategyMapper.selectById(strategyId);
        if (strategy == null) {
            throw new ServiceException("策略不存在: " + strategyId);
        }
        return strategy;
    }

    private RiskStrategyVersion requireVersion(Long versionId) {
        RiskStrategyVersion version = versionId == null ? null : strategyVersionMapper.selectById(versionId);
        if (version == null) {
            throw new ServiceException("策略版本不存在: " + versionId);
        }
        return version;
    }
}
