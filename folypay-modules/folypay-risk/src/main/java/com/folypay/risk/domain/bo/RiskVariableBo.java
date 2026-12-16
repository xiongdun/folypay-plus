package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskVariable;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险变量定义业务对象 risk_variable。
 */
@Data
@AutoMapper(target = RiskVariable.class, reverseConvertGenerate = false)
public class RiskVariableBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变量ID */
    @NotNull(message = "变量ID不能为空", groups = EditGroup.class)
    private Long variableId;
    /** 变量编码(唯一且不复用) */
    @NotBlank(message = "变量编码不能为空", groups = {AddGroup.class, EditGroup.class})
    private String variableCode;
    /** 变量名称 */
    @NotBlank(message = "变量名称不能为空", groups = {AddGroup.class, EditGroup.class})
    private String variableName;
    /** 业务定义 */
    @NotBlank(message = "业务定义不能为空", groups = {AddGroup.class, EditGroup.class})
    private String businessDefinition;
    /** 数据类型 */
    @NotBlank(message = "数据类型不能为空", groups = {AddGroup.class, EditGroup.class})
    private String dataType;
    /** 数值总精度 */
    private Integer numericPrecision;
    /** 数值小数位 */
    private Integer numericScale;
    /** 计量单位 */
    private String unit;
    /** 来源类型 */
    @NotBlank(message = "来源类型不能为空", groups = {AddGroup.class, EditGroup.class})
    private String sourceType;
    /** 默认来源编码 */
    @NotBlank(message = "来源编码不能为空", groups = {AddGroup.class, EditGroup.class})
    private String sourceCode;
    /** 责任人用户ID */
    private Long ownerId;
    /** 数据密级 */
    private String sensitiveLevel;
    /** 当前已发布版本 */
    private String currentVersion;
    /** 变量状态 */
    private String variableStatus;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
