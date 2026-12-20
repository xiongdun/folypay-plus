package com.folypay.credit.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 双人复核决定命令。
 */
@Data
public class CreditReviewDecisionBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "requestId 不能为空")
    @Size(max = 128, message = "requestId 不能超过128字符")
    private String requestId;

    @NotNull(message = "approved 不能为空")
    private Boolean approved;

    @Size(max = 500, message = "复核意见不能超过500字符")
    private String note;
}
