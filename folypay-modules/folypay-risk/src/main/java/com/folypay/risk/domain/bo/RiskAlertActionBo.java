package com.folypay.risk.domain.bo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 人工创建风险处置任务的命令。 */
@Data
public class RiskAlertActionBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "处置类型", example = "MANUAL_CHECK")
    @NotBlank
    private String actionType;

    @Schema(description = "申请原因", example = "贷后专员复核后申请人工核查")
    @NotBlank
    private String reason;

    @Schema(description = "附加上下文JSON，由服务端生成实际处置命令")
    private String requestPayload;

    @Schema(description = "外部审批标识")
    private Long approvalId;
}
