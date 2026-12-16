package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 风险变量血缘 risk_variable_lineage。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_variable_lineage")
public class RiskVariableLineage extends BaseEntity {

    /** 血缘ID */
    @TableId(value = "lineage_id")
    private Long lineageId;
    /** 所属变量版本ID */
    private Long variableVersionId;
    /** 上游类型(DATASOURCE/VARIABLE/MODEL) */
    private String sourceType;
    /** 上游对象ID */
    private Long sourceId;
    /** 上游对象编码 */
    private String sourceCode;
    /** 上游版本 */
    private String sourceVersion;
    /** 下游类型(VARIABLE/STRATEGY/MODEL/VARIABLE_SET) */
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
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
