package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.vo.RiskStrategyReleaseVo;

import java.util.List;

/**
 * 风险策略发布记录数据层。
 */
public interface RiskStrategyReleaseMapper extends BaseMapperPlus<RiskStrategyRelease, RiskStrategyReleaseVo> {

    /** 按唯一发布单号查询 */
    default RiskStrategyRelease selectByReleaseNo(String releaseNo) {
        return selectOne(QueryBuilder.lambda(RiskStrategyRelease.class)
            .eq(RiskStrategyRelease::getReleaseNo, releaseNo)
            .build());
    }

    /** 查询策略发布历史 */
    default List<RiskStrategyRelease> selectByStrategyId(Long strategyId) {
        return selectList(QueryBuilder.lambda(RiskStrategyRelease.class)
            .eq(RiskStrategyRelease::getStrategyId, strategyId)
            .orderByAsc(RiskStrategyRelease::getReleaseId)
            .build());
    }

    /** 查询已批准且到达计划生效时间的发布 */
    default List<RiskStrategyRelease> selectDueReleases(java.time.LocalDateTime now) {
        return selectList(QueryBuilder.lambda(RiskStrategyRelease.class)
            .eq(RiskStrategyRelease::getApprovalStatus, "APPROVED")
            .eq(RiskStrategyRelease::getReleaseStatus, "PENDING")
            .le(RiskStrategyRelease::getEffectiveTime, now)
            .and(query -> query.isNull(RiskStrategyRelease::getExpireTime)
                .or().gt(RiskStrategyRelease::getExpireTime, now))
            .orderByAsc(RiskStrategyRelease::getEffectiveTime)
            .orderByAsc(RiskStrategyRelease::getReleaseId)
            .build());
    }

    /** 查询决策开始时可见的生效发布快照 */
    default List<RiskStrategyRelease> selectActiveByStrategyId(Long strategyId) {
        return selectList(QueryBuilder.lambda(RiskStrategyRelease.class)
            .eq(RiskStrategyRelease::getStrategyId, strategyId)
            .eq(RiskStrategyRelease::getReleaseStatus, "ACTIVE")
            .eq(RiskStrategyRelease::getApprovalStatus, "APPROVED")
            .orderByAsc(RiskStrategyRelease::getReleaseId)
            .build());
    }
}
