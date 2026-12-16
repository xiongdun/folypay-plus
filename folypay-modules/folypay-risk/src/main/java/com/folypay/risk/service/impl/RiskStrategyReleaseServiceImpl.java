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
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyGuardrailEvaluator;
import com.folypay.risk.core.strategy.StrategyGuardrailMetrics;
import com.folypay.risk.core.strategy.StrategyGuardrailResult;
import com.folypay.risk.core.strategy.StrategyReleaseSelector;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.core.strategy.StrategyRuntimeRelease;
import com.folypay.risk.core.strategy.StrategyShadowResult;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.bo.RiskStrategyReleaseBo;
import com.folypay.risk.domain.bo.RiskStrategyRollbackBo;
import com.folypay.risk.domain.vo.RiskStrategyReleaseVo;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.IRiskStrategyVersionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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

    @Autowired(required = false)
    private RiskOperationalMetrics operationalMetrics;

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
            .orderByAsc(RiskStrategyRelease::getReleaseId)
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
        release.setApprover("");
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
        if (!"PENDING".equals(release.getApprovalStatus()) || !"PENDING".equals(release.getReleaseStatus())) {
            throw new ServiceException("仅待审批发布申请可以审批");
        }
        strategyVersionService.assertPublishable(release.getStrategyVersionId(), "ROLLBACK".equals(release.getReleaseType()));
        release.setApprovalStatus("APPROVED");
        release.setApprover(approver.trim());
        release.setApprovalTime(LocalDateTime.now());
        release.setApprovalOpinion(opinion == null ? "" : opinion);
        if (strategyReleaseMapper.updateById(release) <= 0) {
            throw new ServiceException("策略发布审批保存失败");
        }
        return MapstructUtils.convert(release, RiskStrategyReleaseVo.class);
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
        strategyVersionService.assertPublishable(release.getStrategyVersionId(), "ROLLBACK".equals(release.getReleaseType()));
        RiskStrategyVersion version = requireVersion(release.getStrategyVersionId());
        if ("ONLINE".equals(release.getReleaseMode())) {
            RiskStrategy strategy = requireStrategy(release.getStrategyId());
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
    public RiskStrategyReleaseVo pause(Long releaseId) {
        RiskStrategyRelease release = requireRelease(releaseId);
        if (!"ACTIVE".equals(release.getReleaseStatus())) {
            throw new ServiceException("仅生效发布可以暂停放量");
        }
        release.setReleaseStatus("PAUSED");
        strategyReleaseMapper.updateById(release);
        return MapstructUtils.convert(release, RiskStrategyReleaseVo.class);
    }

    @Override
    public RiskStrategyReleaseVo stop(Long releaseId) {
        RiskStrategyRelease release = requireRelease(releaseId);
        if (FINAL_STATUSES.contains(release.getReleaseStatus())) {
            throw new ServiceException("发布已结束，不能重复停止");
        }
        release.setReleaseStatus("STOPPED");
        release.setActualEndTime(LocalDateTime.now());
        strategyReleaseMapper.updateById(release);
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
    public StrategyGuardrailResult evaluateGuardrail(Long releaseId, StrategyGuardrailMetrics metrics) {
        RiskStrategyRelease release = requireRelease(releaseId);
        if (!"ACTIVE".equals(release.getReleaseStatus())) {
            throw new ServiceException("仅生效发布可以执行护栏评估");
        }
        StrategyGuardrailResult result = guardrailEvaluator.evaluate(release.getGuardrailJson(), metrics);
        if (!result.passed()) {
            log.warn("策略发布护栏越界，暂停继续放量 releaseId={}, violations={}", releaseId, result.violations());
            release.setReleaseStatus("PAUSED");
            strategyReleaseMapper.updateById(release);
        }
        return result;
    }

    @Override
    public StrategyExecutionSession beginDecision(Long strategyId, StrategyRouteContext context) {
        RiskStrategy strategy = requireStrategy(strategyId);
        if (!strategy.getSceneCode().equals(context.sceneCode())) {
            throw new ServiceException("决策场景与策略不一致");
        }
        List<StrategyRuntimeRelease> releases = strategyReleaseMapper.selectActiveByStrategyId(strategyId).stream()
            .map(this::runtimeRelease)
            .toList();
        return releaseSelector.select(releases, strategy.getCurrentReleaseId(), context);
    }

    private StrategyRuntimeRelease runtimeRelease(RiskStrategyRelease release) {
        RiskStrategyVersion version = requireVersion(release.getStrategyVersionId());
        CompiledStrategy compiled = strategyVersionService.getCompiledStrategy(version.getStrategyVersionId());
        return new StrategyRuntimeRelease(release.getReleaseId(), release.getStrategyId(),
            version.getStrategyVersionId(), version.getVersionNo(), version.getArtifactHash(), release.getSceneCode(),
            release.getReleaseType(), release.getReleaseMode(), release.getReleaseStatus(), release.getApprovalStatus(),
            release.getProductId(), release.getChannel(), release.getCustomerGroup(), release.getTrafficRate(),
            release.getEffectiveTime(), release.getExpireTime(), compiled);
    }

    @Override
    public StrategyExecutionResult executeDecision(StrategyExecutionSession session, Map<String, ?> variables) {
        if (session == null) {
            throw new ServiceException("策略执行会话不能为空");
        }
        StrategyExecutionResult result = session.execute(variables);
        for (StrategyShadowResult shadow : result.shadows()) {
            recordShadowDiff(shadow.result().releaseId(), shadow);
        }
        if (operationalMetrics != null) {
            operationalMetrics.recordStrategy(result);
        }
        return result;
    }

    @Override
    public void recordShadowDiff(Long releaseId, StrategyShadowResult shadowResult) {
        RiskStrategyRelease release = requireRelease(releaseId);
        if (!"SHADOW".equals(release.getReleaseMode()) || !"ACTIVE".equals(release.getReleaseStatus())) {
            throw new ServiceException("仅生效影子发布可以记录模拟差异");
        }
        if (shadowResult == null || !releaseId.equals(shadowResult.result().releaseId())) {
            throw new ServiceException("影子结果与发布ID不一致");
        }
        release.setShadowDiffSummary(JsonUtils.toJsonString(shadowResult));
        strategyReleaseMapper.updateById(release);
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
