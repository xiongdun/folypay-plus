package com.folypay.credit.api.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 商城客户行为事件批量上报命令；授权记录由信贷侧按申请解析，不由客户端传入。
 *
 * @author xiongdun
 * @since 2026/12/27
 */
@Data
public class RemoteCreditBehaviorReportBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "商城订单编号不能为空")
    private String mallOrderNo;

    @NotBlank(message = "授信申请编号不能为空")
    private String creditApplyNo;

    @NotNull(message = "商城客户账户ID不能为空")
    private Long customerUserId;

    @NotBlank(message = "批次号不能为空")
    private String batchNo;

    private String sessionId;

    private String sourcePlatform;

    private String sdkVersion;

    private String deviceId;

    private String ip;

    @Valid
    @NotEmpty(message = "行为事件列表不能为空")
    private List<RemoteCreditBehaviorEventItemBo> events = new ArrayList<>();
}
