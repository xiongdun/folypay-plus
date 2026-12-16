package com.folypay.risk.domain.bo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 人工处理风险预警状态的命令。 */
@Data
public class RiskAlertStatusBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "目标状态", allowableValues = {"ESCALATED", "DOWNGRADED", "CLOSED"}, example = "CLOSED")
    @NotBlank
    @Pattern(regexp = "ESCALATED|DOWNGRADED|CLOSED")
    private String status;

    @Schema(description = "状态变更原因", example = "人工确认风险已解除")
    @NotBlank
    private String reason;
}
