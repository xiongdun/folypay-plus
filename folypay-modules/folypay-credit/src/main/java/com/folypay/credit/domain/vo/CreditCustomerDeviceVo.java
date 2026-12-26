package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.credit.domain.CreditCustomerDevice;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 进件设备/行为信息视图对象 credit_customer_device
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerDevice.class)
public class CreditCustomerDeviceVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long applyId;
    private Long customerId;
    private String documentType;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String documentNumber;

    @Sensitive(strategy = SensitiveStrategy.CHINESE_NAME, perms = "credit:customer:sensitive")
    private String customerName;

    @Sensitive(strategy = SensitiveStrategy.MASK_HIGH_SECURITY, perms = "credit:customer:sensitive")
    private String deviceId;
    private String brand;
    private String model;
    private String os;
    private String osVersion;
    @Sensitive(strategy = SensitiveStrategy.MASK_HIGH_SECURITY, perms = "credit:customer:sensitive")
    private String imei;
    private String idfa;
    private String gaid;
    @Sensitive(strategy = SensitiveStrategy.IPV4, perms = "credit:customer:sensitive")
    private String ip;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String simOperator;
    private String appVersion;
    private String rooted;
    private String emulator;
    private String networkType;
    private String deviceHash;
    private String proxyFlag;
    private String sensorConsistent;
    private String captureVersion;
    private String deviceRiskSummary;
    private String missingReason;
    private LocalDateTime createTime;

}
