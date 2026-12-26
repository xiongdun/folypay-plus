package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskModelMonitorSnapshot;
import com.folypay.risk.domain.vo.RiskModelMonitorSnapshotVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/** 模型监控快照数据层。 */
public interface RiskModelMonitorSnapshotMapper
    extends BaseMapperPlus<RiskModelMonitorSnapshot, RiskModelMonitorSnapshotVo> {

    @Select("select * from risk_model_monitor_snapshot where model_version_id = #{modelVersionId} "
        + "and window_type = #{windowType} and window_start_time = #{windowStartTime} and del_flag = '0' limit 1")
    RiskModelMonitorSnapshot selectByUnique(@Param("modelVersionId") Long modelVersionId,
                                            @Param("windowType") String windowType,
                                            @Param("windowStartTime") LocalDateTime windowStartTime);

    @Select("select * from risk_model_monitor_snapshot where model_version_id = #{modelVersionId} "
        + "and del_flag = '0' order by window_end_time desc, snapshot_id desc")
    List<RiskModelMonitorSnapshot> selectByVersion(@Param("modelVersionId") Long modelVersionId);
}
