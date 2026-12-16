package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskVariableLineage;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险变量血缘视图对象 risk_variable_lineage。
 */
@Data
@AutoMapper(target = RiskVariableLineage.class)
public class RiskVariableLineageVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 血缘ID */
    private Long lineageId;
    /** 所属变量版本ID */
    private Long variableVersionId;
    /** 上游类型 */
    private String sourceType;
    /** 上游对象ID */
    private Long sourceId;
    /** 上游对象编码 */
    private String sourceCode;
    /** 上游版本 */
    private String sourceVersion;
    /** 下游类型 */
    private String targetType;
    /** 下游对象ID */
    private Long targetId;
    /** 下游对象编码 */
    private String targetCode;
    /** 下游版本 */
    private String targetVersion;
    /** 关系类型 */
    private String relationType;
    /** 依赖路径或循环路径(JSON) */
    private String dependencyPath;
    /** 备注 */
    private String remark;
    /** 创建部门 */
    private Long createDept;
    /** 创建者 */
    private Long createBy;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新者 */
    private Long updateBy;
    /** 更新时间 */
    private LocalDateTime updateTime;
}
