package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.risk.domain.RiskVariableLineage;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险变量血缘业务对象 risk_variable_lineage。
 */
@Data
@AutoMapper(target = RiskVariableLineage.class, reverseConvertGenerate = false)
public class RiskVariableLineageBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 血缘ID */
    private Long lineageId;
    /** 所属变量版本ID */
    @NotNull(message = "变量版本ID不能为空", groups = AddGroup.class)
    private Long variableVersionId;
    /** 上游类型 */
    @NotBlank(message = "上游类型不能为空", groups = AddGroup.class)
    private String sourceType;
    /** 上游对象ID */
    private Long sourceId;
    /** 上游对象编码 */
    @NotBlank(message = "上游对象编码不能为空", groups = AddGroup.class)
    private String sourceCode;
    /** 上游版本 */
    private String sourceVersion;
    /** 下游类型 */
    @NotBlank(message = "下游类型不能为空", groups = AddGroup.class)
    private String targetType;
    /** 下游对象ID */
    private Long targetId;
    /** 下游对象编码 */
    @NotBlank(message = "下游对象编码不能为空", groups = AddGroup.class)
    private String targetCode;
    /** 下游版本 */
    private String targetVersion;
    /** 关系类型 */
    @NotBlank(message = "关系类型不能为空", groups = AddGroup.class)
    private String relationType;
    /** 依赖路径或循环路径(JSON) */
    private String dependencyPath;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
