package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskYDef;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/** 风险Y定义业务对象。 */
@Data
@AutoMapper(target = RiskYDef.class, reverseConvertGenerate = false)
public class RiskYDefBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** Y定义ID */
    @NotNull(message = "Y定义ID不能为空", groups = EditGroup.class)
    private Long yDefId;
    /** Y定义编码 */
    @NotBlank(message = "Y定义编码不能为空", groups = AddGroup.class)
    private String yCode;
    /** Y定义名称 */
    @NotBlank(message = "Y定义名称不能为空", groups = AddGroup.class)
    private String yName;
    /** 版本号 */
    @NotBlank(message = "Y定义版本不能为空", groups = AddGroup.class)
    private String versionNo;
    /** 业务定义 */
    @NotBlank(message = "业务定义不能为空", groups = AddGroup.class)
    private String businessDefinition;
    /** 结构化Y口径(JSON) */
    private String definitionJson;
    /** 观察期天数 */
    @NotNull(message = "观察期不能为空", groups = AddGroup.class)
    @Min(value = 0, message = "观察期不能小于0")
    private Integer observationDays;
    /** 表现期天数 */
    @NotNull(message = "表现期不能为空", groups = AddGroup.class)
    @Min(value = 1, message = "表现期必须大于0")
    private Integer performanceDays;
    /** 好客户定义 */
    private String goodDefinition;
    /** 坏客户定义 */
    private String badDefinition;
    /** 不确定样本定义 */
    private String indeterminateDefinition;
    /** 成熟与失效规则(JSON) */
    private String maturityRule;
    /** 定义状态，仅用于查询 */
    private String yStatus;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
