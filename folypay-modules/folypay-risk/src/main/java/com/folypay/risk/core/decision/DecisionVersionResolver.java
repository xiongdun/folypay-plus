package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.cache.RiskDecisionCacheReadiness;
import com.folypay.risk.core.strategy.StrategyArtifactDegradeException;
import com.folypay.risk.core.strategy.StrategyExecutionSession;
import com.folypay.risk.core.strategy.StrategyRouteContext;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 在单次决策开始时通过批准发布路由固定全部运行版本。
 */
@Component
@RequiredArgsConstructor
public class DecisionVersionResolver {

    private final RiskStrategyMapper strategyMapper;
    private final RiskStrategyVersionMapper strategyVersionMapper;
    private final IRiskStrategyReleaseService strategyReleaseService;

    @Autowired(required = false)
    private RiskDecisionCacheReadiness cacheReadiness;

    @Autowired(required = false)
    private DecisionRouteSnapshotService routeSnapshotService;

    /**
     * 选择冠军或灰度发布并固定影子集合、变量集和制品版本。
     *
     * @param context 单次决策上下文
     * @return 本次执行不可漂移的版本指针
     */
    public DecisionVersion resolve(DecisionContext context) {
        if (cacheReadiness != null) {
            cacheReadiness.assertReady();
        }
        RiskDecision decision = context.getDecision();
        DecisionRouteSnapshot snapshot = routeSnapshotService == null ? null
            : routeSnapshotService.load(decision.getSceneCode());
        RiskStrategy strategy = snapshot == null ? strategyMapper.selectEnabledByScene(decision.getSceneCode())
            : snapshot.strategy().toDomain();
        if (strategy == null) {
            throw new ServiceException("当前场景没有启用的策略主档: " + decision.getSceneCode());
        }
        StrategyRouteContext route = new StrategyRouteContext(decision.getSceneCode(), decision.getProductId(),
            decision.getChannel(), decision.getCustomerGroup(), stableRouteKey(decision), decision.getDecisionTime());
        StrategyExecutionSession session;
        try {
            session = snapshot == null ? strategyReleaseService.beginDecision(strategy.getStrategyId(), route)
                : strategyReleaseService.beginDecision(strategy.getStrategyId(), route, snapshot);
        } catch (StrategyArtifactDegradeException exception) {
            RiskStrategyVersion degradedVersion = snapshot == null
                ? strategyVersionMapper.selectById(exception.strategyVersionId())
                : snapshotVersion(snapshot, exception.strategyVersionId());
            if (degradedVersion == null) {
                throw new ServiceException("策略制品降级缺少固定版本记录: " + exception.strategyVersionId(), exception);
            }
            String degradedOfflineVersion = text(context.getRequest().getContextSnapshot().get("offlineDataVersion"));
            if (degradedOfflineVersion == null) {
                throw new ServiceException("请求缺少固定的离线数据版本: offlineDataVersion");
            }
            context.setArtifactDegrade(exception);
            decision.setStrategyId(strategy.getStrategyId());
            decision.setVariableSetId(exception.variableSetId());
            decision.setExecutionMode("REAL");
            return new DecisionVersion(exception.strategyVersion(), exception.releaseId(),
                exception.variableSetVersion(), degradedOfflineVersion, exception.engineVersion(),
                exception.artifactHash());
        }
        if (session == null) {
            throw new ServiceException("发布路由未返回固定执行会话: " + decision.getSceneCode());
        }
        RiskStrategyVersion version = snapshot == null ? strategyVersionMapper.selectById(session.strategyVersionId())
            : snapshotVersion(snapshot, session.strategyVersionId());
        if (version == null || !Objects.equals(version.getVersionNo(), session.strategyVersion())
            || version.getVariableSetId() == null || StringUtils.isBlank(version.getVariableSetVersion())
            || StringUtils.isBlank(version.getEngineVersion())) {
            throw new ServiceException("选中发布缺少一致的策略版本、冻结变量集或引擎版本: " + session.releaseId());
        }
        String offlineDataVersion = text(context.getRequest().getContextSnapshot().get("offlineDataVersion"));
        if (offlineDataVersion == null) {
            throw new ServiceException("请求缺少固定的离线数据版本: offlineDataVersion");
        }
        context.setStrategySession(session);
        context.setExperimentId(session.experimentId());
        context.setExperimentGroup(session.experimentGroup());
        decision.setStrategyId(strategy.getStrategyId());
        decision.setVariableSetId(version.getVariableSetId());
        decision.setExecutionMode("REAL");
        return new DecisionVersion(session.strategyVersion(), session.releaseId(), version.getVariableSetVersion(),
            offlineDataVersion, version.getEngineVersion(), session.artifactHash());
    }

    private String stableRouteKey(RiskDecision decision) {
        if (StringUtils.isNotBlank(decision.getRequestId())) {
            return decision.getRequestId();
        }
        return String.valueOf(decision.getCustomerId());
    }

    private RiskStrategyVersion snapshotVersion(DecisionRouteSnapshot snapshot, Long strategyVersionId) {
        DecisionRouteSnapshot.Version version = snapshot.version(strategyVersionId);
        return version == null ? null : version.toDomain();
    }

    private String text(Object value) {
        if (value == null || StringUtils.isBlank(value.toString())) {
            return null;
        }
        return value.toString();
    }
}
