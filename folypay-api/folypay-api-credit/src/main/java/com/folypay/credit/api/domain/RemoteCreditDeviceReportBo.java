package com.folypay.credit.api.domain;

import com.folypay.credit.api.domain.apply.DeviceInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 商城客户设备基础信号上报命令；客户身份由商城会话解析后传入。
 *
 * @author xiongdun
 * @since 2026/12/27
 */
@Data
public class RemoteCreditDeviceReportBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "商城订单编号不能为空")
    private String mallOrderNo;

    @NotBlank(message = "授信申请编号不能为空")
    private String creditApplyNo;

    @NotNull(message = "商城客户账户ID不能为空")
    private Long customerUserId;

    @Valid
    @NotNull(message = "设备信号不能为空")
    private DeviceInfo device;
}
