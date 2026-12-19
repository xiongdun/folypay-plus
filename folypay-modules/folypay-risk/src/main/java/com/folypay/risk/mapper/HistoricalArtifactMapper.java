package com.folypay.risk.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

/**
 * 回放专用历史模型制品只读查询。
 */
public interface HistoricalArtifactMapper {

    /** 严格按模型版本、版本号、URI 和哈希定位历史制品。 */
    @Select("""
        select algorithm_type as "algorithmType", variable_set_id as "variableSetId",
               variable_set_version as "variableSetVersion", config_json as "artifactContent",
               engine_version as "engineVersion", approval_status as "approvalStatus"
          from risk_model_version
         where model_version_id = #{modelVersionId}
           and version_no = #{modelVersion}
           and artifact_uri = #{artifactUri}
           and artifact_hash = #{artifactHash}
           and del_flag = '0'
        """)
    Map<String, Object> findModelArtifact(@Param("modelVersionId") Long modelVersionId,
                                          @Param("modelVersion") String modelVersion,
                                          @Param("artifactUri") String artifactUri,
                                          @Param("artifactHash") String artifactHash);
}
