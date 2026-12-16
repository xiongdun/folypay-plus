package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskModel;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/** 风险模型主档业务对象。 */
@Data
@AutoMapper(target = RiskModel.class, reverseConvertGenerate = false)
public class RiskModelBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 模型ID */
    @NotNull(message = "模型ID不能为空", groups = EditGroup.class)
    private Long modelId;
    /** 模型编码 */
    @NotBlank(message = "模型编码不能为空", groups = AddGroup.class)
    @Size(max = 64, message = "模型编码长度不能超过64")
    private String modelCode;
    /** 模型名称 */
    @NotBlank(message = "模型名称不能为空", groups = AddGroup.class)
    @Size(max = 128, message = "模型名称长度不能超过128")
    private String modelName;
    /** 模型用途 */
    @NotBlank(message = "模型用途不能为空", groups = AddGroup.class)
    private String modelPurpose;
    /** 适用场景 */
    @NotBlank(message = "适用场景不能为空", groups = AddGroup.class)
    private String sceneCode;
    /** 算法类型 */
    @NotBlank(message = "算法类型不能为空", groups = AddGroup.class)
    private String algorithmType;
    /** 负责人用户ID */
    private Long ownerId;
    /** 模型状态，仅用于查询 */
    private String modelStatus;
    /** 模型说明 */
    @Size(max = 1000, message = "模型说明长度不能超过1000")
    private String description;
    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
