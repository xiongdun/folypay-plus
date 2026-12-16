package com.folypay.risk.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 人工复审任务分派命令。
 */
@Data
public class RiskReviewAssignBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 被分派处理人ID */
    @NotNull(message = "处理人ID不能为空")
    private Long assigneeId;

    /** 被分派处理人姓名 */
    @NotBlank(message = "处理人姓名不能为空")
    @Size(max = 64, message = "处理人姓名长度不能超过64")
    private String assigneeName;
}
