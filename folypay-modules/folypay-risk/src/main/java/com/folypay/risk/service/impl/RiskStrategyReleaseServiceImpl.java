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
import com.folypay.risk.core.decision.DecisionRouteSnapshot;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.ShadowDiffSummary;
import com.folypay.risk.core.strategy.StrategyArtifactDegradeException;
import com.folypay.risk.core.strategy.StrategyDegradePolicy;
import com.folypay.risk.core.strategy.StrategyGuardrailMetricsCollector;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyGuardrailEvaluator;
import com.folypay.risk.core.strategy.StrategyGuardrailMetrics;
import com.folypay.risk.core.strategy.StrategyGuardrailResult;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.core.strategy.StrategyRuntimeRelease;
import com.folypay.risk.core.strategy.StrategyShadowResult;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.bo.RiskStrategyReleaseBo;
import com.folypay.risk.domain.bo.RiskStrategyRollbackBo;
import com.folypay.risk.domain.vo.RiskStrategyReleaseVo;
import com.folypay.risk.domain.vo.RiskStrategyShadowDiffVo;
import com.folypay.risk.domain.RiskStrategyShadowDiff;
import com.folypay.risk.mapper.RiskExperimentMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyShadowDiffMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.IRiskStrategyVersionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * 风险策略发布、灰度路由、护栏和新增记录回滚服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskStrategyReleaseServiceImpl extends ServiceImpl<RiskStrategyReleaseMapper, RiskStrategyRelease>
    implements IRiskStrategyReleaseService {

    private static final Set<String> RELEASE_MODES = Set.of("ONLINE", "SHADOW", "GRAY");
    private static final Set<String> FINAL_STATUSES = Set.of("STOPPED", "ROLLED_BACK", "FINISHED");

    private final RiskStrategyReleaseMapper strategyReleaseMapper;
    private final RiskStrategyMapper strategyMapper;
    private final RiskStrategyVersionMapper strategyVersionMapper;
    private final IRiskStrategyVersionService strategyVersionService;
    private final StrategyReleaseSelector releaseSelector;
    private final StrategyGuardrailEvaluator guardrailEvaluator;

    @Value("${risk.strategy.credit.fraud-stage-required:false}")
    private boolean creditFraudStageRequired;

    @Autowired(required = false)
    private RiskOperationalMetrics operationalMetrics;

    @Autowired(required = false)
    private RiskStrategyShadowDiffMapper shadowDiffMapper;

    @Autowired(required = false)
    private RiskExperimentMapper experimentMapper;

    @Autowired(required = false)
    private StrategyGuardrailMetricsCollector guardrailMetricsCollector;

    @Autowired(required = false)
    private RiskDecisionArtifactCache decisionArtifactCache;

    @Override
    public RiskStrategyReleaseVo queryById(Long releaseId) {
        return strategyReleaseMapper.selectVoById(releaseId);
    }

    @Override
    public PageResult<RiskStrategyReleaseVo> queryPageList(RiskStrategyReleaseBo bo, PageQuery pageQuery) {
        Page<RiskStrategyReleaseVo> result = strategyReleaseMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    public List<RiskStrategyReleaseVo> queryList(RiskStrategyReleaseBo bo) {
        return strategyReleaseMapper.selectVoList(buildQueryWrapper(bo));
    }

    @Override
    public List<RiskStrategyReleaseVo> queryByStrategyId(Long strategyId) {
        return MapstructUtils.convert(strategyReleaseMapper.selectByStrategyId(strategyId), RiskStrategyReleaseVo.class);
    }

    private LambdaQueryWrapper<RiskStrategyRelease> buildQueryWrapper(RiskStrategyReleaseBo bo) {
        return QueryBuilder.lambda(RiskStrategyRelease.class)
            .eqIfPresent(RiskStrategyRelease::getStrategyId, bo.getStrategyId())
            .eqIfPresent(RiskStrategyRelease::getStrategyVersionId, bo.getStrategyVersionId())
            .eqIfText(RiskStrategyRelease::getSceneCode, bo.getSceneCode())
            .eqIfText(RiskStrategyRelease::getReleaseMode, bo.getReleaseMode())
            .eqIfText(RiskStrategyRelease::getReleaseStatus, bo.getReleaseStatus())
            .eqIfText(RiskStrategyRelease::getApprovalStatus, bo.getApprovalStatus())
            .orderByDesc(RiskStrategyRelease::getCreateTime)
            .orderByDesc(RiskStrategyRelease::getReleaseId)
            .build();
    }

    @Override
    public RiskStrategyReleaseVo createRelease(RiskStrategyReleaseBo bo) {
        return insertRelease(bo, "NEW", null, requireStrategy(bo.getStrategyId()).getCurrentReleaseId());
    }

    private RiskStrategyReleaseVo insertRelease(RiskStrategyReleaseBo bo, String releaseType,
                                                Long rollbackTargetVersionId, Long previousReleaseId) {
        RiskStrategy strategy = requireStrategy(bo.getStrategyId());
        RiskStrategyVersion version = requireVersion(bo.getStrategyVersionId());
        if (!Objects.equals(version.getStrategyId(), strategy.getStrategyId())
            || !strategy.getSceneCode().equals(bo.getSceneCode())) {
            throw new ServiceException("发布策略、版本或场景不一致");
        }
        CreditFraudStageGuard.assertReleaseAllowed(creditFraudStageRequired, strategy, version,
            bo.getReleaseMode(), "ROLLBACK".equals(releaseType) ? "回滚" : "创建发布");
        strategyVersionService.assertPublishable(version.getStrategyVersionId(), "ROLLBACK".equals(releaseType));
        RiskStrategyRelease release = MapstructUtils.convert(bo, RiskStrategyRelease.class);
        validateRelease(release, bo.getObservationDays());
        long id = IdWorker.getId();
        release.setReleaseId(id);
        release.setReleaseNo(StringUtils.isBlank(release.getReleaseNo()) ? "REL-" + id : release.getReleaseNo());
        release.setReleaseType(releaseType);
        release.setRollbackTargetVersionId(rollbackTargetVersionId);
        release.setPreviousReleaseId(previousReleaseId);
        release.setApprovalStatus("PENDING");
        release.setReleaseStatus("PENDING");
        release.setSubmitter(release.getSubmitter() == null ? "" : release.getSubmitter().trim());
        int requiredApprovals = release.getRequiredApprovals() == null ? 1 : release.getRequiredApprovals();
        if (requiredApprovals < 1 || requiredApprovals > 2) {
            throw new ServiceException("所需审批人数必须为1或2");
        }
        release.setRequiredApprovals(requiredApprovals);
        release.setApprover("");
        release.setSecondApprover("");
        release.setSecondApprovalTime(null);
        release.setSecondApprovalOpinion("");
        release.setApprovalHistoryJson("");
        release.setApprovalTime(null);
        release.setApprovalOpinion("");
        release.setActualStartTime(null);
        release.setActualEndTime(null);
        release.setShadowDiffSummary("");
        release.setGuardrailJson(mergeObservationDays(release.getGuardrailJson(), bo.getObservationDays()));
        try {
            if (strategyReleaseMapper.insert(release) <= 0) {
                throw new ServiceException("策略发布申请保存失败");
            }
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("发布单号已存在: " + release.getReleaseNo(), exception);
        }
        bo.setReleaseId(release.getReleaseId());
        bo.setReleaseNo(release.getReleaseNo());
        if (operationalMetrics != null) {
            operationalMetrics.recordReleaseOperation(releaseType);
        }
        return MapstructUtils.convert(release, RiskStrategyReleaseVo.class);
    }

    private void validateRelease(RiskStrategyRelease release, Integer observationDays) {
        if (release == null || !RELEASE_MODES.contains(release.getReleaseMode())) {
            throw new ServiceException("发布模式必须为ONLINE、SHADOW或GRAY");
        }
        if (StringUtils.isBlank(release.getSceneCode())) {
            throw new ServiceException("发布场景不能为空");
        }
        if (release.getEffectiveTime() == null) {
            release.setEffectiveTime(LocalDateTime.now());
        }
        if (release.getExpireTime() != null && !release.getExpireTime().isAfter(release.getEffectiveTime())) {
            throw new ServiceException("发布失效时间必须晚于生效时间");
        }
        BigDecimal trafficRate = release.getTrafficRate() == null ? BigDecimal.valueOf(100) : release.getTrafficRate();
        if (trafficRate.signum() < 0 || trafficRate.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ServiceException("发布流量比例必须在0至100之间");
        }
        if (!"ONLINE".equals(release.getReleaseMode()) && trafficRate.signum() == 0) {
            throw new ServiceException("影子或灰度发布的流量比例必须大于0");
        }
        if ("ONLINE".equals(release.getReleaseMode())) {
            trafficRate = BigDecimal.valueOf(100);
            release.setProductId(null);
            release.setChannel("");
            release.setCustomerGroup("");
        }
        release.setTrafficRate(trafficRate);
        if (StringUtils.isNotBlank(release.getRouteRuleJson()) && !JsonUtils.isJsonObject(release.getRouteRuleJson())) {
            throw new ServiceException("发布路由规则必须为JSON对象");
        }
        if (StringUtils.isNotBlank(release.getGuardrailJson()) && !JsonUtils.isJsonObject(release.getGuardrailJson())) {
            throw new ServiceException("发布护栏必须为JSON对象");
        }
        if (observationDays != null && (observationDays < 0 || observationDays > 3650)) {
            throw new ServiceException("发布观察期必须在0至3650天之间");
        }
        guardrailEvaluator.observationDays(mergeObservationDays(release.getGuardrailJson(), observationDays));
    }

    private String mergeObservationDays(String guardrailJson, Integer observationDays) {
        Map<String, Object> guardrail = StringUtils.isBlank(guardrailJson)
            ? new LinkedHashMap<>() : new LinkedHashMap<>(JsonUtils.parseMap(guardrailJson));
        if (observationDays != null) {
            guardrail.put("observationDays", observationDays);
        }
        return JsonUtils.toJsonString(guardrail);
    }

    @Override
    public RiskStrategyReleaseVo approve(Long releaseId, String approver, String opinion) {
        if (StringUtils.isBlank(approver)) {
            throw new ServiceException("审批人不能为空");
        }
        RiskStrategyRelease release = requireRelease(releaseId);
        if ((!"PENDING".equals(release.getApprovalStatus()) && !"PENDING_SECOND".equals(release.getApprovalStatus()))
            || !"PENDING".equals(release.getReleaseStatus())) {
            throw new ServiceException("仅待审批发布申请可以审批");
        }
        String normalizedApprover = approver.trim();
        String submitter = release.getSubmitter() == null ? "" : release.getSubmitter().trim();
        List<Map<String, Object>> history = approvalHistory(release);
        if (!submitter.isEmpty() && submitter.equals(normalizedApprover)) {
            history.add(approvalEntry("SELF_APPROVAL_REJECTED", normalizedApprover, opinion));
            release.setApprovalHistoryJson(JsonUtils.toJsonString(history));
            strategyReleaseMapper.updateById(release);
            throw new ServiceException("发布提交人不能审批自己提交的发布: " + normalizedApprover);
        }
        RiskStrategy approvalStrategy = requireStrategy(release.getStrategyId());
        RiskStrategyVersion approvalVersion = requireVersion(release.getStrategyVersionId());
        CreditFraudStageGuard.assertReleaseAllowed(creditFraudStageRequired, approvalStrategy, approvalVersion,
            release.getReleaseMode(), "审批发布");
        strategyVersionService.assertPublishable(release.getStrategyVersionId(), "ROLLBACK".equals(release.getReleaseType()));
        int requiredApprovals = release.getRequiredApprovals() == null ? 1 : release.getRequiredApprovals();
        LocalDateTime now = LocalDateTime.now();
        if ("PENDING_SECOND".equals(release.getApprovalStatus())
            || (requiredApprovals >= 2 && "PENDING".equals(release.getApprovalStatus()))) {
            boolean first = "PENDING".equals(release.getApprovalStatus());
            if (first) {
                release.setApprovalStatus("PENDING_SECOND");
                release.setApprover(normalizedApprover);
                release.setApprovalTime(now);
                release.setApprovalOpinion(opinion == null ? "" : opinion);
                history.add(approvalEntry("APPROVED_FIRST", normalizedApprover, opinion));
            } else {
                if (normalizedApprover.equals(release.getApprover())) {
                    throw new ServiceException("双人复核必须由不同审批人完成");
                }
                release.setApprovalStatus("APPROVED");
                release.setSecondApprover(normalizedApprover);
                release.setSecondApprovalTime(now);
                release.setSecondApprovalOpinion(opinion == null ? "" : opinion);
                history.add(approvalEntry("APPROVED_SECOND", normalizedApprover, opinion));
            }
        } else {
            release.setApprovalStatus("APPROVED");
            release.setApprover(normalizedApprover);
            release.setApprovalTime(now);
            release.setApprovalOpinion(opinion == null ? "" : opinion);
            history.add(approvalEntry("APPROVED", normalizedApprover, opinion));
        }
        release.setApprovalHistoryJson(JsonUtils.toJsonString(history));
        if (strategyReleaseMapper.updateById(release) <= 0) {
            throw new ServiceException("策略发布审批保存失败");
        }
        return MapstructUtils.convert(release, RiskStrategyReleaseVo.class);
    }

    private List<Map<String, Object>> approvalHistory(RiskStrategyRelease release) {
        String history = release.getApprovalHistoryJson();
        List<Map<String, Object>> result = new ArrayList<>();
        if (StringUtils.isBlank(history)) {
            return result;
        }
        try {
            List<?> parsed = JsonUtils.parseObject(history, List.class);
            if (parsed != null) {
                for (Object item : parsed) {
                    if (item instanceof Map<?, ?> map) {
                        Map<String, Object> copy = new LinkedHashMap<>();
                        map.forEach((key, value) -> copy.put(String.valueOf(key), value));
                        result.add(copy);
                    }
                }
            }
            return result;
        } catch (RuntimeException exception) {
            throw new ServiceException("发布审批历史JSON不合法", exception);
        }
    }

    private Map<String, Object> approvalEntry(String action, String approver, String opinion) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("action", action);
        entry.put("approver", approver);
        entry.put("time", LocalDateTime.now().toString());
        entry.put("opinion", opinion == null ? "" : opinion);
        return entry;
    }

    @Override
    public RiskStrategyReleaseVo activate(Long releaseId) {
        return activateAt(releaseId, LocalDateTime.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskStrategyReleaseVo activateAt(Long releaseId, LocalDateTime activationTime) {
        if (activationTime == null) {
            throw new ServiceException("发布激活时点不能为空");
        }
        RiskStrategyRelease release = requireRelease(releaseId);
        if (!"APPROVED".equals(release.getApprovalStatus()) || !"PENDING".equals(release.getReleaseStatus())) {
            throw new ServiceException("仅已批准且待生效的发布可以激活");
        }
        if (activationTime.isBefore(release.getEffectiveTime())) {
            return MapstructUtils.convert(release, RiskStrategyReleaseVo.class);
        }
        if (release.getExpireTime() != null && !activationTime.isBefore(release.getExpireTime())) {
            throw new ServiceException("发布已失效，不能激活");
        }
        RiskStrategy activationStrategy = requireStrategy(release.getStrategyId());
        RiskStrategyVersion version = requireVersion(release.getStrategyVersionId());
        CreditFraudStageGuard.assertReleaseAllowed(creditFraudStageRequired, activationStrategy, version,
            release.getReleaseMode(), "激活发布");
        strategyVersionService.assertPublishable(release.getStrategyVersionId(), "ROLLBACK".equals(release.getReleaseType()));
        if ("ONLINE".equals(release.getReleaseMode())) {
            RiskStrategy strategy = activationStrategy;
            boolean switched = strategyMapper.compareAndSwitchChampion(strategy.getStrategyId(),
                release.getPreviousReleaseId(), release.getReleaseId(), version.getVersionNo());
            if (!switched) {
                throw new ServiceException("当前冠军已变化，不能激活过期发布申请，请重新创建发布");
            }
            closePreviousRelease(release, activationTime);
        }
        release.setReleaseStatus("ACTIVE");
        release.setActualStartTime(activationTime);
        if (strategyReleaseMapper.updateById(release) <= 0) {
            throw new ServiceException("策略发布激活失败");
        }
        strategyVersionService.markPublished(version.getStrategyVersionId(), activationTime);
        advanceEpoch("release-activated:" + releaseId);
        if (operationalMetrics != null) {
            operationalMetrics.recordReleaseOperation("ACTIVATE");
        }
        return MapstructUtils.convert(release, RiskStrategyReleaseVo.class);
    }

    private void closePreviousRelease(RiskStrategyRelease current, LocalDateTime activationTime) {
        if (current.getPreviousReleaseId() == null) {
            return;
        }
        RiskStrategyRelease previous = requireRelease(current.getPreviousReleaseId());
        previous.setReleaseStatus("ROLLBACK".equals(current.getReleaseType()) ? "ROLLED_BACK" : "FINISHED");
        previous.setActualEndTime(activationTime);
        if (strategyReleaseMapper.updateById(previous) <= 0) {
            throw new ServiceException("上一发布状态保存失败");
        }
    }

    @Override
    public int activateDueReleases(LocalDateTime now) {
        if (now == null) {
            throw new ServiceException("定时激活时点不能为空");
        }
        List<RiskStrategyRelease> due = strategyReleaseMapper.selectDueReleases(now);
        int activated = 0;
        for (RiskStrategyRelease release : due) {
            try {
                RiskStrategyReleaseVo result = activateAt(release.getReleaseId(), now);
                if ("ACTIVE".equals(result.getReleaseStatus())) {
                    activated++;
                }
            } catch (RuntimeException exception) {
                log.warn("策略发布定时激活跳过 releaseId={}, reason={}", release.getReleaseId(), exception.getMessage());
            }
        }
        return activated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskStrategyReleaseVo pause(Long releaseId) {
        RiskStrategyRelease release = requireRelease(releaseId);
        if (!"ACTIVE".equals(release.getReleaseStatus())) {
            throw new ServiceException("仅生效发布可以暂停放量");
        }
        release.setReleaseStatus("PAUSED");
        if (strategyReleaseMapper.updateById(release) <= 0) {
            throw new ServiceException("策略发布暂停状态保存失败");
        }
        advanceEpoch("release-paused:" + releaseId);
        return MapstructUtils.convert(release, RiskStrategyReleaseVo.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskStrategyReleaseVo stop(Long releaseId) {
        RiskStrategyRelease release = requireRelease(releaseId);
        if (FINAL_STATUSES.contains(release.getReleaseStatus())) {
            throw new ServiceException("发布已结束，不能重复停止");
        }
        release.setReleaseStatus("STOPPED");
        release.setActualEndTime(LocalDateTime.now());
        if (strategyReleaseMapper.updateById(release) <= 0) {
            throw new ServiceException("策略发布停止状态保存失败");
        }
        advanceEpoch("release-stopped:" + releaseId);
        return MapstructUtils.convert(release, RiskStrategyReleaseVo.class);
    }

    @Override
    public RiskStrategyReleaseVo createRollback(Long currentReleaseId, RiskStrategyRollbackBo bo) {
        RiskStrategyRelease current = requireRelease(currentReleaseId);
        if (!"ONLINE".equals(current.getReleaseMode())) {
            throw new ServiceException("只能从当前ONLINE发布创建回滚");
        }
        RiskStrategyVersion target = requireVersion(bo.getTargetVersionId());
        if (!Objects.equals(target.getStrategyId(), current.getStrategyId())) {
            throw new ServiceException("回滚目标版本不属于当前策略");
        }
        RiskStrategyReleaseBo releaseBo = new RiskStrategyReleaseBo();
        releaseBo.setStrategyId(current.getStrategyId());
        releaseBo.setStrategyVersionId(target.getStrategyVersionId());
        releaseBo.setSceneCode(current.getSceneCode());
        releaseBo.setReleaseMode("ONLINE");
        releaseBo.setTrafficRate(BigDecimal.valueOf(100));
        releaseBo.setEffectiveTime(bo.getEffectiveTime() == null ? LocalDateTime.now() : bo.getEffectiveTime());
        releaseBo.setRemark(bo.getReason());
        return insertRelease(releaseBo, "ROLLBACK", target.getStrategyVersionId(), currentReleaseId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyGuardrailResult evaluateGuardrail(Long releaseId, StrategyGuardrailMetrics metrics) {
        RiskStrategyRelease release = requireRelease(releaseId);
        if (!"ACTIVE".equals(release.getReleaseStatus())) {
            throw new ServiceException("仅生效发布可以执行护栏评估");
        }
        StrategyGuardrailResult result = guardrailEvaluator.evaluate(release.getGuardrailJson(), metrics);
        if (!result.passed()) {
            log.warn("策略发布护栏越界，暂停继续放量 releaseId={}, violations={}", releaseId, result.violations());
            release.setReleaseStatus("PAUSED");
            if (strategyReleaseMapper.updateById(release) <= 0) {
                throw new ServiceException("策略发布护栏暂停状态保存失败");
            }
            advanceEpoch("release-guardrail-paused:" + releaseId);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyGuardrailResult evaluateGuardrailAutomatically(Long releaseId, LocalDateTime startTime,
                                                                  LocalDateTime endTime) {
        RiskStrategyRelease release = requireRelease(releaseId);
        if (!"ACTIVE".equals(release.getReleaseStatus())) {
            throw new ServiceException("仅生效发布可以执行护栏评估");
        }
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new ServiceException("护栏自动采集观察窗口不合法");
        }
        if (guardrailMetricsCollector == null) {
            throw new ServiceException("护栏自动采集组件未配置");
        }
        StrategyGuardrailMetrics metrics = guardrailMetricsCollector.collect(releaseId, startTime, endTime);
        if (metrics.sampleCount() == 0) {
            return new StrategyGuardrailResult(true, List.of(), false, null);
        }
        StrategyGuardrailResult result = evaluateGuardrail(releaseId, metrics);
        if (result.passed()) {
            return result;
        }
        String rollback = release.getPreviousReleaseId() == null
            ? "建议暂停当前发布并人工确认后续版本"
            : "建议暂停并回滚至发布 " + release.getPreviousReleaseId();
        log.warn("策略发布护栏自动采集越界，已暂停 releaseId={}, violations={}", releaseId, result.violations());
        return new StrategyGuardrailResult(false, result.violations(), true, rollback);
    }

    private void advanceEpoch(String reason) {
        if (decisionArtifactCache != null) {
            decisionArtifactCache.advanceEpoch(reason);
        }
    }

    @Override
    public List<RiskStrategyShadowDiffVo> queryShadowDiff(Long releaseId, LocalDateTime startTime,
                                                           LocalDateTime endTime) {
        requireRelease(releaseId);
        if (shadowDiffMapper == null) {
            return List.of();
        }
        return MapstructUtils.convert(shadowDiffMapper.selectByReleaseAndTime(releaseId, startTime, endTime),
            RiskStrategyShadowDiffVo.class);
    }

    @Override
    public ShadowDiffSummary summarizeShadowDiff(Long releaseId, LocalDateTime startTime, LocalDateTime endTime) {
        List<RiskStrategyShadowDiffVo> samples = queryShadowDiff(releaseId, startTime, endTime);
        Map<String, Long> distribution = new LinkedHashMap<>();
        Map<String, Long> byVersion = new TreeMap<>();
        Map<String, Long> byProduct = new TreeMap<>();
        Map<String, Long> byChannel = new TreeMap<>();
        Map<String, Long> byDate = new TreeMap<>();
        long differences = 0;
        long failures = 0;
        String version = "";
        for (RiskStrategyShadowDiffVo sample : samples) {
            boolean failed = "Y".equals(sample.getFailedFlag());
            boolean different = "Y".equals(sample.getDifferentFlag());
            if (failed) {
                failures++;
            }
            if (different) {
                differences++;
            }
            String bucket = failed ? "FAILED" : different ? "CHANGED" : "SAME";
            distribution.merge(bucket, 1L, Long::sum);
            String sampleVersion = sample.getStrategyVersion() == null ? "" : sample.getStrategyVersion();
            if (version.isEmpty()) {
                version = sampleVersion;
            }
            byVersion.merge(sampleVersion, 1L, Long::sum);
            byProduct.merge(String.valueOf(sample.getProductId()), 1L, Long::sum);
            byChannel.merge(sample.getChannel() == null ? "" : sample.getChannel(), 1L, Long::sum);
            String date = sample.getDecisionTime() == null ? "" : sample.getDecisionTime().toLocalDate().toString();
            byDate.merge(date, 1L, Long::sum);
        }
        return new ShadowDiffSummary(releaseId, version, samples.size(), differences, failures,
            distribution, byVersion, byProduct, byChannel, byDate, samples);
    }

    @Override
    public StrategyExecutionSession beginDecision(Long strategyId, StrategyRouteContext context) {
        RiskStrategy strategy = requireStrategy(strategyId);
        if (!strategy.getSceneCode().equals(context.sceneCode())) {
            throw new ServiceException("决策场景与策略不一致");
        }
        List<RiskStrategyRelease> activeReleases = strategyReleaseMapper.selectActiveByStrategyId(strategyId);
        Map<Long, RiskStrategyVersion> versionsById = new LinkedHashMap<>();
        List<Long> versionIds = activeReleases.stream().map(RiskStrategyRelease::getStrategyVersionId)
            .filter(Objects::nonNull).distinct().toList();
        if (!versionIds.isEmpty()) {
            List<RiskStrategyVersion> versions = strategyVersionMapper.selectByIds(versionIds);
            if (versions != null) {
                versions.forEach(version -> versionsById.put(version.getStrategyVersionId(), version));
            }
        }
        List<StrategyRuntimeRelease> releases = activeReleases.stream()
            .map(release -> runtimeRelease(release, strategy, versionsById.get(release.getStrategyVersionId())))
            .toList();
        StrategyExecutionSession session = releaseSelector.select(releases, strategy.getCurrentReleaseId(), context);
        return applyExperiments(session, strategyId, context,
            experimentMapper == null ? List.of() : experimentMapper.selectRunningByScene(context.sceneCode()), null);
    }

    @Override
    public StrategyExecutionSession beginDecision(Long strategyId, StrategyRouteContext context,
                                                   DecisionRouteSnapshot snapshot) {
        if (snapshot == null || snapshot.strategy() == null) {
            throw new ServiceException("实时路由快照缺少启用策略");
        }
        if (!Objects.equals(strategyId, snapshot.strategy().strategyId())) {
            throw new ServiceException("实时路由快照策略标识不一致");
        }
        RiskStrategy strategy = snapshot.strategy().toDomain();
        if (!strategy.getSceneCode().equals(context.sceneCode())) {
            throw new ServiceException("决策场景与策略不一致");
        }
        Map<Long, RiskStrategyVersion> versionsById = new LinkedHashMap<>();
        snapshot.versions().forEach(version -> versionsById.put(version.strategyVersionId(), version.toDomain()));
        List<StrategyRuntimeRelease> releases = snapshot.releases().stream()
            .map(DecisionRouteSnapshot.Release::toDomain)
            .map(release -> runtimeRelease(release, strategy, versionsById.get(release.getStrategyVersionId())))
            .toList();
        StrategyExecutionSession session = releaseSelector.select(releases, strategy.getCurrentReleaseId(), context);
        List<RiskExperiment> experiments = snapshot.experiments().stream()
            .map(DecisionRouteSnapshot.Experiment::toDomain).toList();
        return applyExperiments(session, strategyId, context, experiments, snapshot);
    }

    private StrategyExecutionSession applyExperiments(StrategyExecutionSession session, Long strategyId,
                                                       StrategyRouteContext context, List<RiskExperiment> running,
                                                       DecisionRouteSnapshot snapshot) {
        if (running == null || running.isEmpty()) {
            return session;
        }
        for (RiskExperiment experiment : running) {
            if (!Objects.equals(experiment.getChampionId(), strategyId)
                || context.decisionTime().isBefore(experiment.getStartTime())
                || (experiment.getEndTime() != null && !context.decisionTime().isBefore(experiment.getEndTime()))
                || !releaseSelector.matchesScopeAndTraffic(experiment.getExperimentId(), experiment.getProductId(),
                    experiment.getChannel(), experiment.getCustomerGroup(), experiment.getTrafficRate(), context)) {
                continue;
            }
            RiskStrategyVersion challengerVersion = snapshot == null ? requireVersion(experiment.getChallengerVersionId())
                : snapshotVersion(snapshot, experiment.getChallengerVersionId());
            CompiledStrategy challengerCompiled = strategyVersionService.getCompiledStrategy(
                challengerVersion.getStrategyVersionId());
            StrategyRuntimeRelease challenger = new StrategyRuntimeRelease(experiment.getExperimentId(),
                experiment.getChallengerId(), challengerVersion.getStrategyVersionId(),
                challengerVersion.getVersionNo(), challengerVersion.getArtifactHash(), experiment.getSceneCode(),
                "EXPERIMENT", "GRAY", "ACTIVE", "APPROVED", experiment.getProductId(), experiment.getChannel(),
                experiment.getCustomerGroup(), experiment.getTrafficRate(), experiment.getStartTime(),
                experiment.getEndTime(), challengerCompiled);
            return releaseSelector.withChallenger(session, challenger, experiment.getExperimentId(), "CHALLENGER");
        }
        return session;
    }

    private RiskStrategyVersion snapshotVersion(DecisionRouteSnapshot snapshot, Long strategyVersionId) {
        DecisionRouteSnapshot.Version version = snapshot.version(strategyVersionId);
        if (version == null) {
            throw new ServiceException("实时路由快照缺少策略版本: " + strategyVersionId);
        }
        return version.toDomain();
    }

    private StrategyRuntimeRelease runtimeRelease(RiskStrategyRelease release, RiskStrategy strategy,
                                                  RiskStrategyVersion version) {
        if (version == null) {
            throw new ServiceException("发布关联的策略版本不存在: " + release.getStrategyVersionId());
        }
        CompiledStrategy compiled;
        try {
            compiled = strategyVersionService.getCompiledStrategy(version.getStrategyVersionId());
            if (compiled == null) {
                throw new ServiceException("策略制品未返回编译对象");
            }
        } catch (RuntimeException exception) {
            throw artifactDegrade(release, strategy, version, exception);
        }
        return new StrategyRuntimeRelease(release.getReleaseId(), release.getStrategyId(),
            version.getStrategyVersionId(), version.getVersionNo(), version.getArtifactHash(), release.getSceneCode(),
            release.getReleaseType(), release.getReleaseMode(), release.getReleaseStatus(), release.getApprovalStatus(),
            release.getProductId(), release.getChannel(), release.getCustomerGroup(), release.getTrafficRate(),
            release.getEffectiveTime(), release.getExpireTime(), compiled);
    }

    private RuntimeException artifactDegrade(RiskStrategyRelease release, RiskStrategy strategy,
                                             RiskStrategyVersion version, RuntimeException cause) {
        String path;
        try {
            path = StrategyDegradePolicy.artifactPath(version.getDegradePolicyJson());
        } catch (RuntimeException invalid) {
            return new ServiceException("策略级降级配置非法: " + invalid.getMessage(), invalid);
        }
        if (path == null || StrategyDegradePolicy.FAIL.equals(path)) {
            return new ServiceException("策略制品不可加载且未批准MANUAL/WAITING_DATA降级: "
                + (cause == null ? "unknown" : cause.getMessage()), cause);
        }
        String code = cause != null && cause.getMessage() != null && cause.getMessage().contains("哈希")
            ? "STRATEGY_HASH_MISMATCH" : "STRATEGY_ARTIFACT_UNAVAILABLE";
        return new StrategyArtifactDegradeException(strategy.getStrategyId(), release.getReleaseId(),
            version.getStrategyVersionId(), version.getVersionNo(), version.getVariableSetId(),
            version.getVariableSetVersion(), version.getEngineVersion(), version.getArtifactHash(), path, code,
            cause == null ? "strategy artifact unavailable" : cause.getMessage());
    }

    @Override
    public StrategyExecutionResult executeDecision(StrategyExecutionSession session, Map<String, ?> variables) {
        if (session == null) {
            throw new ServiceException("策略执行会话不能为空");
        }
        StrategyExecutionResult result = session.execute(variables);
        for (StrategyShadowResult shadow : result.shadows()) {
            try {
                recordShadowDiff(shadow.result().releaseId(), shadow, session.routeContext(),
                    session.championReleaseId());
            } catch (RuntimeException exception) {
                log.warn("影子差异记录失败，不影响主决策 releaseId={}, reason={}",
                    shadow.result().releaseId(), exception.getMessage());
            }
        }
        if (session.experimentId() != null && experimentMapper != null) {
            recordExperimentSample(session.experimentId(), session.experimentGroup());
        }
        if (operationalMetrics != null) {
            operationalMetrics.recordStrategy(result);
        }
        return result;
    }

    private void recordExperimentSample(Long experimentId, String group) {
        try {
            RiskExperiment experiment = experimentMapper.selectById(experimentId);
            if (experiment == null || !"RUNNING".equals(experiment.getExperimentStatus())) {
                return;
            }
            long count = experiment.getSampleCount() == null ? 0L : experiment.getSampleCount();
            experiment.setSampleCount(count + 1);
            experimentMapper.updateById(experiment);
        } catch (RuntimeException exception) {
            log.warn("实验样本计数更新失败 experimentId={}, reason={}", experimentId, exception.getMessage());
        }
    }

    @Override
    public void recordShadowDiff(Long releaseId, StrategyShadowResult shadowResult) {
        recordShadowDiff(releaseId, shadowResult, shadowResult == null ? null : shadowResult.routeContext(), null);
    }

    private void recordShadowDiff(Long releaseId, StrategyShadowResult shadowResult,
                                  StrategyRouteContext routeContext, Long championReleaseId) {
        RiskStrategyRelease release = requireRelease(releaseId);
        if (!"SHADOW".equals(release.getReleaseMode()) || !"ACTIVE".equals(release.getReleaseStatus())) {
            throw new ServiceException("仅生效影子发布可以记录模拟差异");
        }
        if (shadowResult == null || !releaseId.equals(shadowResult.result().releaseId())) {
            throw new ServiceException("影子结果与发布ID不一致");
        }
        riskStrategyShadowDiffMapperInsert(release, shadowResult, routeContext, championReleaseId);
        release.setShadowDiffSummary(JsonUtils.toJsonString(shadowResult));
        strategyReleaseMapper.updateById(release);
    }

    private void riskStrategyShadowDiffMapperInsert(RiskStrategyRelease release, StrategyShadowResult shadowResult,
                                                   StrategyRouteContext routeContext, Long championReleaseId) {
        if (shadowDiffMapper == null) {
            return;
        }
        RiskStrategyVersion version = versionMapperLookup(release.getStrategyVersionId());
        RiskStrategyShadowDiff diff = new RiskStrategyShadowDiff();
        diff.setDiffId(IdWorker.getId());
        diff.setReleaseId(release.getReleaseId());
        diff.setStrategyId(release.getStrategyId());
        diff.setStrategyVersionId(release.getStrategyVersionId());
        diff.setStrategyVersion(version == null ? "" : version.getVersionNo());
        diff.setChampionReleaseId(championReleaseId);
        diff.setRequestId(routeContext == null ? "" : routeContext.routeKey());
        diff.setProductId(routeContext == null ? release.getProductId() : routeContext.productId());
        diff.setChannel(routeContext == null ? release.getChannel() : routeContext.channel());
        diff.setDecisionTime(routeContext == null ? LocalDateTime.now() : routeContext.decisionTime());
        diff.setDifferentFlag(shadowResult.differentFromChampion() ? "Y" : "N");
        diff.setFailedFlag(shadowResult.failed() ? "Y" : "N");
        diff.setFailureReason(shadowResult.failureReason() == null ? "" : shadowResult.failureReason());
        diff.setImpactScope(shadowResult.impactScope());
        diff.setChampionNodesJson(JsonUtils.toJsonString(shadowResult.championNodeIds()));
        diff.setShadowNodesJson(JsonUtils.toJsonString(shadowResult.result().executedNodeIds()));
        diff.setResultSummaryJson(JsonUtils.toJsonString(shadowResult));
        diff.setDelFlag("0");
        shadowDiffMapper.insert(diff);
    }

    private RiskStrategyVersion versionMapperLookup(Long versionId) {
        try {
            return versionId == null ? null : strategyVersionMapper.selectById(versionId);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    @Override
    public RiskStrategyReleaseVo promoteChallenger(RiskExperiment experiment, String approver, String opinion) {
        RiskStrategyReleaseBo bo = new RiskStrategyReleaseBo();
        bo.setStrategyId(experiment.getChallengerId());
        bo.setStrategyVersionId(experiment.getChallengerVersionId());
        bo.setSceneCode(experiment.getSceneCode());
        bo.setReleaseMode("ONLINE");
        bo.setTrafficRate(BigDecimal.valueOf(100));
        bo.setEffectiveTime(LocalDateTime.now());
        bo.setGuardrailJson(experiment.getGuardrailJson());
        bo.setRemark("实验审批晋级: " + experiment.getExperimentCode());
        bo.setSubmitter("SYSTEM");
        bo.setRequiredApprovals(1);
        RiskStrategyReleaseVo created = createRelease(bo);
        approve(created.getReleaseId(), approver, opinion);
        return activate(created.getReleaseId());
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

    private RiskStrategyRelease requireRelease(Long releaseId) {
        RiskStrategyRelease release = releaseId == null ? null : strategyReleaseMapper.selectById(releaseId);
        if (release == null) {
            throw new ServiceException("策略发布记录不存在: " + releaseId);
        }
        return release;
    }
}
