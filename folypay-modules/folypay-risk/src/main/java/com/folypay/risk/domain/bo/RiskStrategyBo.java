package com.folypay.risk.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.risk.domain.RiskStrategy;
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
 * 风险策略主档业务对象。
 */
@Data
@AutoMapper(target = RiskStrategy.class, reverseConvertGenerate = false)
public class RiskStrategyBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 策略ID */
    @NotNull(message = "策略ID不能为空", groups = EditGroup.class)
    private Long strategyId;
    /** 永久唯一策略编码 */
    @NotBlank(message = "策略编码不能为空", groups = AddGroup.class)
    @Size(max = 64, message = "策略编码长度不能超过64")
    private String strategyCode;
    /** 策略名称 */
    @NotBlank(message = "策略名称不能为空", groups = AddGroup.class)
    @Size(max = 128, message = "策略名称长度不能超过128")
    private String strategyName;
    /** 适用场景 */
    @NotBlank(message = "适用场景不能为空", groups = AddGroup.class)
    private String sceneCode;
    /** 策略类型 */
    @NotBlank(message = "策略类型不能为空", groups = AddGroup.class)
    private String strategyType;
    /** 负责人用户ID */
    private Long ownerId;
    /** 策略状态，仅用于查询；状态变更由发布流程执行 */
    private String strategyStatus;
    /** 策略说明 */
    @Size(max = 1000, message = "策略说明长度不能超过1000")
    private String description;
    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
