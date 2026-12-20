package com.folypay.credit.api.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 分期授信取消请求。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class RemoteCreditCancelBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 商城订单编号
     */
    @NotBlank(message = "商城订单编号不能为空")
    @Size(max = 32, message = "商城订单编号长度不能超过32个字符")
    private String mallOrderNo;

    /**
     * 取消请求编号(同一订单取消重试保持不变)
     */
    @NotBlank(message = "取消请求编号不能为空")
    @Size(max = 64, message = "取消请求编号长度不能超过64个字符")
    private String requestId;

    /**
     * 取消原因
     */
    @Size(max = 500, message = "取消原因长度不能超过500个字符")
    private String reason;

}
