package com.folypay.risk.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.risk.domain.RiskListFeatureWide;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * 名单特征宽表数据层。
 */
public interface RiskListFeatureWideMapper extends BaseMapperPlus<RiskListFeatureWide, RiskListFeatureWide> {

    @Select("select * from risk_list_feature_wide where del_flag = '0' and subject_type = #{subjectType} "
        + "and subject_hash = #{subjectHash} and snapshot_time = #{snapshotTime} "
        + "and scoring_version = #{scoringVersion}")
    RiskListFeatureWide selectByUnique(@Param("subjectType") String subjectType,
                                       @Param("subjectHash") String subjectHash,
                                       @Param("snapshotTime") LocalDateTime snapshotTime,
                                       @Param("scoringVersion") String scoringVersion);

    /**
     * 查询指定时点前最近一次评分快照，可按评分版本限定。
     */
    @Select("""
        <script>
        select * from risk_list_feature_wide where del_flag = '0' and subject_type = #{subjectType}
        and subject_hash = #{subjectHash} and snapshot_time &lt;= #{asOf}
        <if test="scoringVersion != null and scoringVersion != ''">
          and scoring_version = #{scoringVersion}
        </if>
        order by snapshot_time desc, feature_id desc limit 1
        </script>
        """)
    RiskListFeatureWide selectLatestAsOf(@Param("subjectType") String subjectType,
                                         @Param("subjectHash") String subjectHash,
                                         @Param("asOf") LocalDateTime asOf,
                                         @Param("scoringVersion") String scoringVersion);
}
