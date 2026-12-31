package com.folypay.risk.core.decision;

import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 代际绑定的实时路由目录快照。
 *
 * <p>快照只包含冠军指针、生效发布、冻结版本索引和运行中实验，不包含客户变量或决策结果。
 * Redis 和本机缓存均以全局代际隔离，任一发布、实验或策略生命周期变化后旧快照不可再读取。</p>
 */
public record DecisionRouteSnapshot(
    String sceneCode,
    Strategy strategy,
    List<Release> releases,
    List<Version> versions,
    List<Experiment> experiments
) {

    public DecisionRouteSnapshot {
        releases = releases == null ? List.of() : List.copyOf(releases);
        versions = versions == null ? List.of() : List.copyOf(versions);
        experiments = experiments == null ? List.of() : List.copyOf(experiments);
    }

    /** 按版本ID读取冻结版本指针。 */
    public Version version(Long strategyVersionId) {
        return versions.stream().filter(version -> version.strategyVersionId().equals(strategyVersionId))
            .findFirst().orElse(null);
    }

    /** 当前启用策略主档的路由投影。 */
    public record Strategy(Long strategyId, String strategyCode, String sceneCode, String currentVersion,
                           Long currentReleaseId, String strategyStatus) {

        public RiskStrategy toDomain() {
            RiskStrategy value = new RiskStrategy();
            value.setStrategyId(strategyId);
            value.setStrategyCode(strategyCode);
            value.setSceneCode(sceneCode);
            value.setCurrentVersion(currentVersion);
            value.setCurrentReleaseId(currentReleaseId);
            value.setStrategyStatus(strategyStatus);
            return value;
        }

        public static Strategy from(RiskStrategy value) {
            return new Strategy(value.getStrategyId(), value.getStrategyCode(), value.getSceneCode(),
                value.getCurrentVersion(), value.getCurrentReleaseId(), value.getStrategyStatus());
        }
    }

    /** 生效发布的路由投影。 */
    public record Release(Long releaseId, Long strategyId, Long strategyVersionId, String sceneCode,
                          String releaseType, String releaseMode, String releaseStatus, String approvalStatus,
                          Long productId, String channel, String customerGroup, BigDecimal trafficRate,
                          LocalDateTime effectiveTime, LocalDateTime expireTime) {

        public RiskStrategyRelease toDomain() {
            RiskStrategyRelease value = new RiskStrategyRelease();
            value.setReleaseId(releaseId);
            value.setStrategyId(strategyId);
            value.setStrategyVersionId(strategyVersionId);
            value.setSceneCode(sceneCode);
            value.setReleaseType(releaseType);
            value.setReleaseMode(releaseMode);
            value.setReleaseStatus(releaseStatus);
            value.setApprovalStatus(approvalStatus);
            value.setProductId(productId);
            value.setChannel(channel);
            value.setCustomerGroup(customerGroup);
            value.setTrafficRate(trafficRate);
            value.setEffectiveTime(effectiveTime);
            value.setExpireTime(expireTime);
            return value;
        }

        public static Release from(RiskStrategyRelease value) {
            return new Release(value.getReleaseId(), value.getStrategyId(), value.getStrategyVersionId(),
                value.getSceneCode(), value.getReleaseType(), value.getReleaseMode(), value.getReleaseStatus(),
                value.getApprovalStatus(), value.getProductId(), value.getChannel(), value.getCustomerGroup(),
                value.getTrafficRate(), value.getEffectiveTime(), value.getExpireTime());
        }
    }

    /** 冻结策略版本的路由投影。 */
    public record Version(Long strategyVersionId, Long strategyId, String versionNo, String versionStatus,
                          String artifactHash, Long variableSetId, String variableSetVersion, String engineVersion,
                          String degradePolicyJson) {

        public RiskStrategyVersion toDomain() {
            RiskStrategyVersion value = new RiskStrategyVersion();
            value.setStrategyVersionId(strategyVersionId);
            value.setStrategyId(strategyId);
            value.setVersionNo(versionNo);
            value.setVersionStatus(versionStatus);
            value.setArtifactHash(artifactHash);
            value.setVariableSetId(variableSetId);
            value.setVariableSetVersion(variableSetVersion);
            value.setEngineVersion(engineVersion);
            value.setDegradePolicyJson(degradePolicyJson);
            return value;
        }

        public static Version from(RiskStrategyVersion value) {
            return new Version(value.getStrategyVersionId(), value.getStrategyId(), value.getVersionNo(),
                value.getVersionStatus(), value.getArtifactHash(), value.getVariableSetId(),
                value.getVariableSetVersion(), value.getEngineVersion(), value.getDegradePolicyJson());
        }
    }

    /** 运行中策略实验的挑战者路由投影。 */
    public record Experiment(Long experimentId, String sceneCode, Long championId, Long challengerId,
                             Long challengerVersionId, Long productId, String channel, String customerGroup,
                             BigDecimal trafficRate, LocalDateTime startTime, LocalDateTime endTime) {

        public RiskExperiment toDomain() {
            RiskExperiment value = new RiskExperiment();
            value.setExperimentId(experimentId);
            value.setSceneCode(sceneCode);
            value.setChampionId(championId);
            value.setChallengerId(challengerId);
            value.setChallengerVersionId(challengerVersionId);
            value.setProductId(productId);
            value.setChannel(channel);
            value.setCustomerGroup(customerGroup);
            value.setTrafficRate(trafficRate);
            value.setStartTime(startTime);
            value.setEndTime(endTime);
            return value;
        }

        public static Experiment from(RiskExperiment value) {
            return new Experiment(value.getExperimentId(), value.getSceneCode(), value.getChampionId(),
                value.getChallengerId(), value.getChallengerVersionId(), value.getProductId(), value.getChannel(),
                value.getCustomerGroup(), value.getTrafficRate(), value.getStartTime(), value.getEndTime());
        }
    }
}
