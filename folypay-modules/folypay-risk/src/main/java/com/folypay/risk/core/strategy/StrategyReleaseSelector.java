package com.folypay.risk.core.strategy;

import com.folypay.common.encrypt.utils.EncryptUtils;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * 按冠军、影子及产品渠道客群灰度规则选择一次决策的固定执行会话。
 */
@Component
public class StrategyReleaseSelector {

    private static final BigInteger BUCKET_COUNT = BigInteger.valueOf(10_000);

    /**
     * 在决策开始时完成全部路由选择。
     *
     * @param releases          当前生效发布快照
     * @param championReleaseId 主档固定的当前冠军发布ID
     * @param context           路由快照
     * @return 不可漂移的执行会话
     */
    public StrategyExecutionSession select(Collection<StrategyRuntimeRelease> releases, Long championReleaseId,
                                           StrategyRouteContext context) {
        List<StrategyRuntimeRelease> candidates = releases == null ? List.of() : releases.stream()
            .filter(release -> context.sceneCode().equals(release.sceneCode()))
            .filter(release -> eligible(release, context))
            .sorted(Comparator.comparing(StrategyRuntimeRelease::releaseId))
            .toList();
        StrategyRuntimeRelease champion = candidates.stream()
            .filter(release -> "ONLINE".equals(release.releaseMode()))
            .filter(release -> championReleaseId == null || championReleaseId.equals(release.releaseId()))
            .max(Comparator.comparing(StrategyRuntimeRelease::releaseId))
            .orElseThrow(() -> new StrategyValidationException("当前场景没有可用的冠军发布: " + context.sceneCode()));
        StrategyRuntimeRelease primary = candidates.stream()
            .filter(release -> "GRAY".equals(release.releaseMode()))
            .filter(release -> matches(release, context))
            .max(Comparator.comparing(StrategyRuntimeRelease::releaseId))
            .orElse(champion);
        List<StrategyRuntimeRelease> shadows = new ArrayList<>();
        for (StrategyRuntimeRelease candidate : candidates) {
            if ("SHADOW".equals(candidate.releaseMode()) && matches(candidate, context)) {
                shadows.add(candidate);
            }
        }
        return new StrategyExecutionSession(champion, primary, shadows, context, null, null);
    }

    /** 在固定会话上将挑战者版本设为本次主执行版本，并保留原冠军及影子集合。 */
    public StrategyExecutionSession withChallenger(StrategyExecutionSession base, StrategyRuntimeRelease challenger,
                                                   Long experimentId, String experimentGroup) {
        if (base == null || challenger == null) {
            throw new StrategyValidationException("实验路由缺少固定会话或挑战者版本");
        }
        return new StrategyExecutionSession(base.championRelease(), challenger, base.shadowReleases(),
            base.routeContext(), experimentId, experimentGroup);
    }

    /**
     * 判断范围及稳定哈希流量是否命中，可用于策略实验的挑战者流量路由。
     *
     * @return true 表示范围、时点和流量均命中
     */
    public boolean matches(StrategyRuntimeRelease release, StrategyRouteContext context) {
        return eligible(release, context) && scopeMatches(release.productId(), release.channel(),
            release.customerGroup(), context) && trafficMatches(release.releaseId(), release.trafficRate(),
            context.routeKey());
    }

    /** 判断实验范围与稳定哈希流量是否命中。 */
    public boolean matchesScopeAndTraffic(Long routeId, Long productId, String channel, String customerGroup,
                                          BigDecimal trafficRate, StrategyRouteContext context) {
        return scopeMatches(productId, channel, customerGroup, context)
            && trafficMatches(routeId, trafficRate, context.routeKey());
    }

    private boolean eligible(StrategyRuntimeRelease release, StrategyRouteContext context) {
        return "ACTIVE".equals(release.releaseStatus()) && "APPROVED".equals(release.approvalStatus())
            && release.effectiveTime() != null && !context.decisionTime().isBefore(release.effectiveTime())
            && (release.expireTime() == null || context.decisionTime().isBefore(release.expireTime()));
    }

    private boolean scopeMatches(Long productId, String channel, String customerGroup,
                                 StrategyRouteContext context) {
        return (productId == null || productId.equals(context.productId()))
            && (channel == null || channel.isBlank() || channel.equals(context.channel()))
            && (customerGroup == null || customerGroup.isBlank() || customerGroup.equals(context.customerGroup()));
    }

    private boolean trafficMatches(Long routeId, BigDecimal trafficRate, String routeKey) {
        if (routeId == null || trafficRate == null || trafficRate.signum() < 0
            || trafficRate.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new StrategyValidationException("稳定哈希路由参数不合法");
        }
        if (trafficRate.signum() == 0) {
            return false;
        }
        if (trafficRate.compareTo(BigDecimal.valueOf(100)) == 0) {
            return true;
        }
        String hash = EncryptUtils.encryptBySha256(routeId + ":" + routeKey);
        int bucket = new BigInteger(hash, 16).mod(BUCKET_COUNT).intValue();
        int threshold = trafficRate.movePointRight(2).intValue();
        return bucket < threshold;
    }
}
