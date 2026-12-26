package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskExperiment;
import com.folypay.risk.domain.vo.RiskExperimentVo;

/**
 * 风险冠军挑战者实验数据层。
 */
public interface RiskExperimentMapper extends BaseMapperPlus<RiskExperiment, RiskExperimentVo> {

    /** 查询指定场景运行中的策略实验 */
    default java.util.List<RiskExperiment> selectRunningByScene(String sceneCode) {
        return selectList(QueryBuilder.lambda(RiskExperiment.class)
            .eq(RiskExperiment::getSceneCode, sceneCode)
            .eq(RiskExperiment::getExperimentStatus, "RUNNING")
            .orderByAsc(RiskExperiment::getExperimentId)
            .build());
    }

    /** 查询指定冠军版本在时间窗内运行中的模型挑战者实验 */
    @org.apache.ibatis.annotations.Select("select * from risk_experiment where subject_type = 'MODEL' "
        + "and champion_version_id = #{championVersionId} and experiment_status = 'RUNNING' and del_flag = '0' "
        + "and start_time <= #{now} and (end_time is null or end_time > #{now}) "
        + "order by experiment_id asc limit 1")
    RiskExperiment selectRunningModelByChampionVersion(
        @org.apache.ibatis.annotations.Param("championVersionId") Long championVersionId,
        @org.apache.ibatis.annotations.Param("now") java.time.LocalDateTime now);

    /** 按唯一实验编码查询 */
    default RiskExperiment selectByCode(String experimentCode) {
        return selectOne(QueryBuilder.lambda(RiskExperiment.class)
            .eq(RiskExperiment::getExperimentCode, experimentCode)
            .build());
    }
}
