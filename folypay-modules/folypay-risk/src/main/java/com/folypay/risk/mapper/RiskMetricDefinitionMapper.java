package com.folypay.risk.mapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskMetricDefinition;
import com.folypay.risk.domain.vo.MetricDefinitionVo;

import java.util.List;

/** 指标定义版本数据层。 */
public interface RiskMetricDefinitionMapper extends BaseMapperPlus<RiskMetricDefinition, MetricDefinitionVo> {

    default RiskMetricDefinition selectLatestByCode(String metricCode) {
        return selectOne(Wrappers.<RiskMetricDefinition>lambdaQuery()
            .eq(RiskMetricDefinition::getMetricCode, metricCode)
            .orderByDesc(RiskMetricDefinition::getVersionNo)
            .last("limit 1"));
    }

    default RiskMetricDefinition selectByCodeAndVersion(String metricCode, Integer versionNo) {
        return selectOne(Wrappers.<RiskMetricDefinition>lambdaQuery()
            .eq(RiskMetricDefinition::getMetricCode, metricCode)
            .eq(RiskMetricDefinition::getVersionNo, versionNo)
            .last("limit 1"));
    }

    default List<RiskMetricDefinition> selectByCode(String metricCode) {
        return selectList(Wrappers.<RiskMetricDefinition>lambdaQuery()
            .eq(RiskMetricDefinition::getMetricCode, metricCode)
            .orderByDesc(RiskMetricDefinition::getVersionNo));
    }
}
