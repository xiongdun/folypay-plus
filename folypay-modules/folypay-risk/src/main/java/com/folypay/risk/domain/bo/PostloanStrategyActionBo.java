package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 贷后策略审批、激活和生命周期操作命令；不接收操作人。 */
@Data
public class PostloanStrategyActionBo {
    @NotBlank(message = "操作原因不能为空")
    @Size(max = 500)
    private String reason;
    private Long expectedChampionVersionId;
}
