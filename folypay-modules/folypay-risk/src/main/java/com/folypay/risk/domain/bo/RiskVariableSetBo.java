package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskVariableSet;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险变量集版本业务对象 risk_variable_set。
 */
@Data
@AutoMapper(target = RiskVariableSet.class, reverseConvertGenerate = false)
public class RiskVariableSetBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变量集ID */
    @NotNull(message = "变量集ID不能为空", groups = EditGroup.class)
    private Long variableSetId;
    /** 变量集编码 */
    @NotBlank(message = "变量集编码不能为空", groups = {AddGroup.class, EditGroup.class})
    private String setCode;
    /** 变量集名称 */
    @NotBlank(message = "变量集名称不能为空", groups = {AddGroup.class, EditGroup.class})
    private String setName;
    /** 变量集版本号 */
    @NotBlank(message = "变量集版本号不能为空", groups = {AddGroup.class, EditGroup.class})
    private String versionNo;
    /** 用途(RULE/STRATEGY/MODEL) */
    @NotBlank(message = "变量集用途不能为空", groups = {AddGroup.class, EditGroup.class})
    private String purpose;
    /** 负责人用户ID */
    private Long ownerId;
    /** 版本状态 */
    private String versionStatus;
    /** 冻结变量集SHA-256哈希 */
    private String artifactHash;
    /** 变量集说明 */
    private String description;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
