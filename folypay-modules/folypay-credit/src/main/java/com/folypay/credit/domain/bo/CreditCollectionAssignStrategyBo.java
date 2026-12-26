package com.folypay.credit.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/** 催收分案策略版本创建命令。 */
@Data
public class CreditCollectionAssignStrategyBo implements Serializable {
    @NotBlank(message = "策略编码不能为空")
    private String strategyCode;
    private String strategyName;
    @NotBlank(message = "策略版本不能为空")
    private String versionNo;
    @NotBlank(message = "分案条件不能为空")
    private String conditionJson;
    private String targetOwnerType = "INTERNAL";
    private String targetQueueCode = "";
    private String targetOwnerId = "";
    private Integer maxCapacity;
    private Integer priority;
    private String remark;
}
