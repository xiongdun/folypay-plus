package com.folypay.credit.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 催收案件领取专用命令。
 */
@Data
public class CreditCollectionClaimBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "requestId 不能为空")
    @Size(max = 128, message = "requestId 不能超过128字符")
    private String requestId;
}
