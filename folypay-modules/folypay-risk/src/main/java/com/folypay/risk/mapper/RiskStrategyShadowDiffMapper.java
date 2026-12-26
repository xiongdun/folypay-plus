package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskStrategyShadowDiff;
import com.folypay.risk.domain.vo.RiskStrategyShadowDiffVo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 影子策略逐请求差异数据层。
 */
public interface RiskStrategyShadowDiffMapper extends BaseMapperPlus<RiskStrategyShadowDiff, RiskStrategyShadowDiffVo> {

    default List<RiskStrategyShadowDiff> selectByReleaseId(Long releaseId) {
        return selectList(QueryBuilder.lambda(RiskStrategyShadowDiff.class)
            .eq(RiskStrategyShadowDiff::getReleaseId, releaseId)
            .orderByAsc(RiskStrategyShadowDiff::getDecisionTime)
            .orderByAsc(RiskStrategyShadowDiff::getDiffId)
            .build());
    }

    default List<RiskStrategyShadowDiff> selectByReleaseAndTime(Long releaseId, LocalDateTime startTime,
                                                                LocalDateTime endTime) {
        return selectList(QueryBuilder.lambda(RiskStrategyShadowDiff.class)
            .eq(RiskStrategyShadowDiff::getReleaseId, releaseId)
            .ge(startTime != null, RiskStrategyShadowDiff::getDecisionTime, startTime)
            .le(endTime != null, RiskStrategyShadowDiff::getDecisionTime, endTime)
            .orderByAsc(RiskStrategyShadowDiff::getDecisionTime)
            .orderByAsc(RiskStrategyShadowDiff::getDiffId)
            .build());
    }
}
