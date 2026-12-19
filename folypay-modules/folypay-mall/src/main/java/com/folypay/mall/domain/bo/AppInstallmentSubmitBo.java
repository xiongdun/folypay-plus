package com.folypay.mall.domain.bo;

import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 正式资料提交请求
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppInstallmentSubmitBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 稳定请求流水号,响应超时后重试保持不变 */
    @NotBlank(message = "请求流水号不能为空")
    @Size(max = 64, message = "请求流水号过长")
    private String requestId;

    /**
     * 完整进件资料;订单、产品、金额和客户身份由服务端覆盖。
     * 不做公共进件模型的级联校验,避免要求客户提供将由服务端覆盖的productId/applyAmount;
     * 报文结构和墨西哥资料约束由提交服务显式校验。
     */
    @NotNull(message = "进件资料不能为空")
    private RemoteApplyMessage application;
}
