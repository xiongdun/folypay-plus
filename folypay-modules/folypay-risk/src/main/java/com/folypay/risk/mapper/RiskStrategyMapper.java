package com.folypay.risk.mapper;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.vo.RiskStrategyVo;

/**
 * 风险策略主档数据层。
 */
public interface RiskStrategyMapper extends BaseMapperPlus<RiskStrategy, RiskStrategyVo> {

    /** 按永久唯一编码查询策略 */
    default RiskStrategy selectByCode(String strategyCode) {
        return selectOne(QueryBuilder.lambda(RiskStrategy.class)
            .eq(RiskStrategy::getStrategyCode, strategyCode)
            .build());
    }

    /** 按场景查询唯一启用的在线策略主档 */
    default RiskStrategy selectEnabledByScene(String sceneCode) {
        return selectOne(QueryBuilder.lambda(RiskStrategy.class)
            .eq(RiskStrategy::getSceneCode, sceneCode)
            .eq(RiskStrategy::getStrategyStatus, "ENABLED")
            .build());
    }

    /** 以当前发布指针为乐观条件切换冠军，避免并发发布相互覆盖 */
    default boolean compareAndSwitchChampion(Long strategyId, Long expectedReleaseId,
                                             Long newReleaseId, String versionNo) {
        LambdaUpdateWrapper<RiskStrategy> update = new LambdaUpdateWrapper<RiskStrategy>()
            .eq(RiskStrategy::getStrategyId, strategyId)
            .set(RiskStrategy::getCurrentReleaseId, newReleaseId)
            .set(RiskStrategy::getCurrentVersion, versionNo)
            .set(RiskStrategy::getStrategyStatus, "ENABLED");
        if (expectedReleaseId == null) {
            update.isNull(RiskStrategy::getCurrentReleaseId);
        } else {
            update.eq(RiskStrategy::getCurrentReleaseId, expectedReleaseId);
        }
        return update(null, update) > 0;
    }
}
