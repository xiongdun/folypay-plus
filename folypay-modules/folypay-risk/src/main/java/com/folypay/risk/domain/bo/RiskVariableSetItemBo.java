package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskVariableSetItem;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险变量集明细业务对象 risk_variable_set_item。
 */
@Data
@AutoMapper(target = RiskVariableSetItem.class, reverseConvertGenerate = false)
public class RiskVariableSetItemBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变量集明细ID */
    @NotNull(message = "变量集明细ID不能为空", groups = EditGroup.class)
    private Long itemId;
    /** 变量集ID */
    @NotNull(message = "变量集ID不能为空", groups = {AddGroup.class, EditGroup.class})
    private Long variableSetId;
    /** 变量ID */
    @NotNull(message = "变量ID不能为空", groups = {AddGroup.class, EditGroup.class})
    private Long variableId;
    /** 固定的变量版本ID */
    @NotNull(message = "变量版本ID不能为空", groups = {AddGroup.class, EditGroup.class})
    private Long variableVersionId;
    /** 变量编码 */
    @NotBlank(message = "变量编码不能为空", groups = {AddGroup.class, EditGroup.class})
    private String variableCode;
    /** 固定的变量版本 */
    @NotBlank(message = "变量版本不能为空", groups = {AddGroup.class, EditGroup.class})
    private String variableVersion;
    /** 在规则或模型中的别名 */
    private String aliasName;
    /** 排序号 */
    private Integer sortNo;
    /** 必要变量标志(Y/N) */
    @NotBlank(message = "必要变量标志不能为空", groups = {AddGroup.class, EditGroup.class})
    private String requiredFlag;
    /** 覆盖变量默认缺失路径 */
    private String missingPolicy;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
