package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 商城客户设备信号上报回执；不返回原始标识或风险结论。
 *
 * @author xiongdun
 * @since 2026/12/27
 */
@Data
public class RemoteCreditDeviceReportResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private boolean accepted;

    private String applyNo;

    private String missingReason;
}
