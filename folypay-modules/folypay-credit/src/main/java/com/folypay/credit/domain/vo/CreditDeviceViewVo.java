package com.folypay.credit.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 设备指纹与环境信号脱敏展示视图，不暴露原始设备标识与 IP。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
public class CreditDeviceViewVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long deviceRecordId;
    private Long applyId;
    private Long customerId;
    private String deviceHashMasked;
    private String deviceIdMasked;
    private String ipMasked;
    private String brand;
    private String model;
    private String os;
    private String osVersion;
    private String appVersion;
    private String rooted;
    private String emulator;
    private String proxyFlag;
    private String sensorConsistent;
    private String captureVersion;
    private String missingReason;
    private boolean requireRecapture;
    private String riskLevel;
    private boolean highRisk;
    private String deviceRiskSummary;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
