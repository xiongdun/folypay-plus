package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskStrategyVersion;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险策略版本业务对象。
 */
@Data
@AutoMapper(target = RiskStrategyVersion.class, reverseConvertGenerate = false)
public class RiskStrategyVersionBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 策略版本ID */
    @NotNull(message = "策略版本ID不能为空", groups = EditGroup.class)
    private Long strategyVersionId;
    /** 策略ID */
    @NotNull(message = "策略ID不能为空", groups = AddGroup.class)
    private Long strategyId;
    /** 版本号，为空时自动递增 */
    @Size(max = 32, message = "版本号长度不能超过32")
    private String versionNo;
    /** 版本状态，仅用于查询 */
    private String versionStatus;
    /** 策略DAG及结构化规则定义(JSON) */
    @NotBlank(message = "策略定义不能为空", groups = AddGroup.class)
    private String definitionJson;
    /** 编译制品URI */
    private String artifactUri;
    /** 兼容引擎版本 */
    private String engineVersion;
    /** 变量集ID */
    private Long variableSetId;
    /** 固定变量集版本 */
    private String variableSetVersion;
    /** 策略级异常降级路径配置(JSON) */
    private String degradePolicyJson;
    /** 版本变更说明 */
    @Size(max = 1000, message = "版本变更说明长度不能超过1000")
    private String changeSummary;
    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
