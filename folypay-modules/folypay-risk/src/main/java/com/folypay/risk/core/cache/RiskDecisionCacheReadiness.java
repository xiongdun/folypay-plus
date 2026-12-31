package com.folypay.risk.core.cache;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.config.properties.RiskDecisionCacheProperties;
import com.folypay.risk.core.decision.DecisionVariablePreparer;
import com.folypay.risk.core.decision.DecisionRouteSnapshotService;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.IRiskModelVersionService;
import com.folypay.risk.service.IRiskStrategyVersionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 启动阶段将当前生效策略、变量执行计划和在线模型制品装入共享缓存，并在完成前阻止决策流量。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RiskDecisionCacheReadiness implements ApplicationRunner {

    private static final Set<String> ONLINE_MODEL_STATUSES = Set.of("APPROVED", "DEPLOYED", "CHALLENGER",
        "DEGRADED", "STANDBY");

    private final RiskDecisionCacheProperties properties;
    private final RiskStrategyReleaseMapper releaseMapper;
    private final RiskStrategyVersionMapper strategyVersionMapper;
    private final RiskModelVersionMapper modelVersionMapper;
    private final RiskModelMapper modelMapper;
    private final IRiskStrategyVersionService strategyVersionService;
    private final IRiskModelVersionService modelVersionService;
    private final DecisionVariablePreparer variablePreparer;

    @Autowired(required = false)
    private DecisionRouteSnapshotService routeSnapshotService;

    private final AtomicReference<State> state = new AtomicReference<>(State.WARMING);

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled() || !properties.getWarmup().isEnabled()) {
            state.set(State.READY);
            return;
        }
        try {
            WarmSummary summary = warmCurrentAssets();
            state.set(State.READY);
            log.info("风险决策共享缓存预热完成 strategies={}, variablePlans={}, routeSnapshots={}, models={}",
                summary.strategies(), summary.variablePlans(), summary.routes(), summary.models());
        } catch (RuntimeException exception) {
            state.set(State.NOT_READY);
            log.error("风险决策共享缓存预热失败，实例不会进入决策流量", exception);
        }
    }

    /** 决策入口调用；预热未完成或失败时拒绝接收流量。 */
    public void assertReady() {
        if (!properties.isEnabled() || !properties.getWarmup().isReadyGateEnabled()) {
            return;
        }
        State current = state.get();
        if (current == State.NOT_READY) {
            throw new ServiceException("风险决策缓存预热失败，当前实例未就绪");
        }
        if (current != State.READY) {
            throw new ServiceException("风险决策缓存仍在预热，当前实例暂未就绪");
        }
    }

    /** 返回当前实例预热状态，供健康探针与测试使用。 */
    public State state() {
        return state.get();
    }

    private WarmSummary warmCurrentAssets() {
        List<RiskStrategyRelease> activeReleases = releaseMapper.selectList(QueryBuilder.lambda(RiskStrategyRelease.class)
            .eq(RiskStrategyRelease::getReleaseStatus, "ACTIVE")
            .eq(RiskStrategyRelease::getApprovalStatus, "APPROVED")
            .orderByAsc(RiskStrategyRelease::getReleaseId)
            .build());
        Map<Long, RiskStrategyVersion> versions = strategyVersions(activeReleases);
        Set<String> warmedPlans = new java.util.HashSet<>();
        int strategyCount = 0;
        int variablePlanCount = 0;
        for (RiskStrategyRelease release : activeReleases) {
            RiskStrategyVersion version = versions.get(release.getStrategyVersionId());
            if (version == null) {
                throw new ServiceException("待预热发布缺少策略版本: " + release.getStrategyVersionId());
            }
            strategyVersionService.getCompiledStrategy(version.getStrategyVersionId());
            strategyCount++;
            if (version.getVariableSetId() != null && version.getVariableSetVersion() != null) {
                String key = version.getVariableSetId() + ":" + version.getVariableSetVersion();
                if (warmedPlans.add(key)) {
                    variablePreparer.warm(version.getVariableSetId(), version.getVariableSetVersion());
                    variablePlanCount++;
                }
            }
        }
        int routeCount = 0;
        if (routeSnapshotService != null) {
            for (String sceneCode : activeReleases.stream().map(RiskStrategyRelease::getSceneCode)
                .filter(Objects::nonNull).distinct().toList()) {
                routeSnapshotService.warm(sceneCode);
                routeCount++;
            }
        }
        List<RiskModelVersion> onlineVersions = modelVersionMapper.selectList(
            QueryBuilder.lambda(RiskModelVersion.class)
                .in(RiskModelVersion::getVersionStatus, ONLINE_MODEL_STATUSES)
                .eq(RiskModelVersion::getApprovalStatus, "APPROVED")
                .orderByAsc(RiskModelVersion::getModelVersionId)
                .build());
        Set<Long> modelIds = onlineVersions.stream().map(RiskModelVersion::getModelId)
            .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        Map<Long, RiskModel> models = new LinkedHashMap<>();
        if (!modelIds.isEmpty()) {
            modelMapper.selectByIds(modelIds).forEach(model -> models.put(model.getModelId(), model));
        }
        int modelCount = 0;
        for (RiskModelVersion version : onlineVersions) {
            RiskModel model = models.get(version.getModelId());
            if (model == null || "RETIRED".equals(model.getModelStatus())) {
                continue;
            }
            modelVersionService.loadOnline(version.getModelVersionId());
            modelCount++;
        }
        return new WarmSummary(strategyCount, variablePlanCount, routeCount, modelCount);
    }

    private Map<Long, RiskStrategyVersion> strategyVersions(List<RiskStrategyRelease> releases) {
        List<Long> ids = releases.stream().map(RiskStrategyRelease::getStrategyVersionId)
            .filter(Objects::nonNull).distinct().toList();
        Map<Long, RiskStrategyVersion> result = new LinkedHashMap<>();
        if (!ids.isEmpty()) {
            strategyVersionMapper.selectByIds(ids).forEach(version ->
                result.put(version.getStrategyVersionId(), version));
        }
        return result;
    }

    /** 当前实例预热状态。 */
    public enum State {
        WARMING,
        READY,
        NOT_READY
    }

    private record WarmSummary(int strategies, int variablePlans, int routes, int models) {
    }
}
