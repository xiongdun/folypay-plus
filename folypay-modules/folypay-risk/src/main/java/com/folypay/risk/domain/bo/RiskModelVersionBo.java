package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskModelVersion;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/** 风险模型版本登记业务对象。 */
@Data
@AutoMapper(target = RiskModelVersion.class, reverseConvertGenerate = false)
public class RiskModelVersionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 模型版本ID */
    @NotNull(message = "模型版本ID不能为空", groups = EditGroup.class)
    private Long modelVersionId;
    /** 模型ID */
    @NotNull(message = "模型ID不能为空", groups = AddGroup.class)
    private Long modelId;
    /** 版本号，为空时自动递增 */
    private String versionNo;
    /** 版本状态，仅用于查询 */
    private String versionStatus;
    /** 算法类型 */
    @NotBlank(message = "算法类型不能为空", groups = AddGroup.class)
    private String algorithmType;
    /** 固定变量集ID */
    @NotNull(message = "变量集ID不能为空", groups = AddGroup.class)
    private Long variableSetId;
    /** 固定变量集版本 */
    @NotBlank(message = "变量集版本不能为空", groups = AddGroup.class)
    private String variableSetVersion;
    /** Y定义版本ID */
    @NotNull(message = "Y定义ID不能为空", groups = AddGroup.class)
    private Long yDefId;
    /** 制品类型 */
    @NotBlank(message = "制品类型不能为空", groups = AddGroup.class)
    private String artifactType;
    /** 制品URI */
    @NotBlank(message = "制品URI不能为空", groups = AddGroup.class)
    private String artifactUri;
    /** 登记的制品SHA-256哈希 */
    @NotBlank(message = "制品哈希不能为空", groups = AddGroup.class)
    private String artifactHash;
    /** 兼容执行引擎版本 */
    @NotBlank(message = "执行引擎版本不能为空", groups = AddGroup.class)
    private String engineVersion;
    /** 制品内容 */
    @NotBlank(message = "制品内容不能为空", groups = AddGroup.class)
    private String configJson;
    /** 开发负责人ID */
    @NotNull(message = "开发负责人不能为空", groups = AddGroup.class)
    private Long developerId;
    /** 训练范围(JSON) */
    private String trainingScope;
    /** 训练样本开始时间 */
    private LocalDateTime trainingStartTime;
    /** 训练样本结束时间 */
    private LocalDateTime trainingEndTime;
    /** 训练样本数 */
    private Long trainingSampleCount;
    /** 备注 */
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
