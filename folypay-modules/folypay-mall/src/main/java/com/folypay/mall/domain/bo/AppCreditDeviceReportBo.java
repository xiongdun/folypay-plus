package com.folypay.mall.domain.bo;

import com.folypay.credit.api.domain.apply.DeviceInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 客户 H5 设备基础信号上报请求；客户身份和授信申请由服务端根据当前登录会话与订单解析。
 *
 * @author xiongdun
 * @since 2026/12/27
 */
@Data
public class AppCreditDeviceReportBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Valid
    @NotNull(message = "设备信号不能为空")
    private DeviceInfo device;
}
