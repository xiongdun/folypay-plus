package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache.BuiltArtifact;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.mapper.RiskExperimentMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 实时路由目录的代际共享读取入口。
 *
 * <p>目录缺失时批量查询权威数据库并构建一次快照；其余决策从 Redis L2 或本机 L1 复用。
 * 任一生命周期写入推进全局代际后，所有旧目录快照立即失效。</p>
 */
@Component
@RequiredArgsConstructor
public class DecisionRouteSnapshotService {

    private final RiskStrategyMapper strategyMapper;
    private final RiskStrategyReleaseMapper releaseMapper;
    private final RiskStrategyVersionMapper versionMapper;
    private final RiskExperimentMapper experimentMapper;
    private final RiskDecisionArtifactCache artifactCache;
    private final JsonMapper jsonMapper;

    /**
     * 读取指定场景当前代际的启用策略、生效发布、冻结版本与运行中实验。
     *
     * @param sceneCode 决策场景
     * @return 可序列化实时路由快照
     */
    public DecisionRouteSnapshot load(String sceneCode) {
        return artifactCache.getOrLoad(RiskDecisionArtifactCache.Kind.ROUTE, sceneCode,
            DecisionRouteSnapshot.class, (snapshot, artifactHash) -> validate(sceneCode, snapshot, artifactHash),
            () -> build(sceneCode));
    }

    /** 预热指定场景的实时路由快照。 */
    public void warm(String sceneCode) {
        load(sceneCode);
    }

    private BuiltArtifact<DecisionRouteSnapshot> build(String sceneCode) {
        RiskStrategy strategy = strategyMapper.selectEnabledByScene(sceneCode);
        if (strategy == null) {
            throw new ServiceException("当前场景没有启用的策略主档: " + sceneCode);
        }
        List<RiskStrategyRelease> activeReleases = releaseMapper.selectActiveByStrategyId(strategy.getStrategyId());
        List<Long> versionIds = activeReleases.stream().map(RiskStrategyRelease::getStrategyVersionId)
            .filter(Objects::nonNull).distinct().toList();
        Map<Long, RiskStrategyVersion> versionsById = new LinkedHashMap<>();
        if (!versionIds.isEmpty()) {
            List<RiskStrategyVersion> versions = versionMapper.selectByIds(versionIds);
            if (versions != null) {
                versions.forEach(version -> versionsById.put(version.getStrategyVersionId(), version));
            }
        }
        List<RiskExperiment> experiments = experimentMapper.selectRunningByScene(sceneCode);
        DecisionRouteSnapshot snapshot = new DecisionRouteSnapshot(sceneCode,
            DecisionRouteSnapshot.Strategy.from(strategy),
            activeReleases.stream().map(DecisionRouteSnapshot.Release::from).toList(),
            versionsById.values().stream().map(DecisionRouteSnapshot.Version::from).toList(),
            experiments == null ? List.of()
                : experiments.stream().map(DecisionRouteSnapshot.Experiment::from).toList());
        return new BuiltArtifact<>(artifactHash(snapshot), snapshot);
    }

    private void validate(String sceneCode, DecisionRouteSnapshot snapshot, String artifactHash) {
        if (snapshot == null || snapshot.strategy() == null || !sceneCode.equals(snapshot.sceneCode())
            || !"ENABLED".equals(snapshot.strategy().strategyStatus())
            || !artifactHash.equals(artifactHash(snapshot))) {
            throw new ServiceException("共享实时路由快照场景、状态或哈希不一致: " + sceneCode);
        }
    }

    private String artifactHash(DecisionRouteSnapshot snapshot) {
        return EncryptUtils.encryptBySha256(jsonMapper.writeValueAsString(snapshot));
    }
}
