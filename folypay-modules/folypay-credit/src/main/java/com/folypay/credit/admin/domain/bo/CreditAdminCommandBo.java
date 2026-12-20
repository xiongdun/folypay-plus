package com.folypay.credit.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 通用管理命令最小字段：请求号、读取版本与原因。具体命令继承扩展。
 */
@Data
public class CreditAdminCommandBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "requestId 不能为空")
    @Size(max = 128, message = "requestId 不能超过128字符")
    private String requestId;

    @NotBlank(message = "expectedVersion 不能为空，请先刷新详情")
    @Size(max = 128, message = "expectedVersion 格式非法")
    private String expectedVersion;

    @Size(max = 500, message = "原因不能超过500字符")
    private String reason;
}
