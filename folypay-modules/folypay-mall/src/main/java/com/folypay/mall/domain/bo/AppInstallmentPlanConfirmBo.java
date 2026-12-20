package com.folypay.mall.domain.bo;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 分期方案确认请求
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppInstallmentPlanConfirmBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 方案确认幂等请求号 */
    @NotBlank(message = "方案确认请求号不能为空")
    @Size(max = 64, message = "方案确认请求号过长")
    private String confirmationRequestId;

    /** 当前可用方案ID */
    @NotBlank(message = "方案ID不能为空")
    @Size(max = 64, message = "方案ID过长")
    private String planId;

    /** 当前方案版本 */
    @NotNull(message = "方案版本不能为空")
    @Min(value = 1, message = "方案版本不合法")
    private Integer planVersion;
}
