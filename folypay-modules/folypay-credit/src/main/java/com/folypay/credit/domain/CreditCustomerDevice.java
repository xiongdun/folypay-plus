package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;

/**
 * 进件设备/行为信息 credit_customer_device(业务级)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_device")
public class CreditCustomerDevice extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "id")
    private Long id;

    /**
     * 授信申请ID
     */
    private Long applyId;

    /**
     * 自然人客户ID(冗余)
     */
    private Long customerId;

    /**
     * 证件类型(冗余)
     */
    private String documentType;

    /**
     * 证件号码(冗余)
     */
    @EncryptField
    private String documentNumber;

    /**
     * 客户姓名(冗余)
     */
    private String customerName;

    /**
     * 设备指纹
     */
    @EncryptField
    private String deviceId;

    /**
     * 品牌
     */
    private String brand;

    /**
     * 型号
     */
    private String model;

    /**
     * 操作系统
     */
    private String os;

    /**
     * 操作系统版本
     */
    private String osVersion;

    /**
     * IMEI
     */
    @EncryptField
    private String imei;

    /**
     * IDFA
     */
    private String idfa;

    /**
     * GAID
     */
    private String gaid;

    /**
     * IP地址
     */
    private String ip;

    /**
     * 经度
     */
    private BigDecimal longitude;

    /**
     * 纬度
     */
    private BigDecimal latitude;

    /**
     * SIM运营商
     */
    private String simOperator;

    /**
     * App版本
     */
    private String appVersion;

    /**
     * 是否root/越狱(0否 1是)
     */
    private String rooted;

    /**
     * 是否模拟器(0否 1是)
     */
    private String emulator;

    /**
     * 网络类型
     */
    private String networkType;

    /**
     * 设备标识哈希(HMAC-SHA256)
     */
    private String deviceHash;

    /**
     * 是否代理/VPN(0否 1是)
     */
    private String proxyFlag;

    /**
     * 传感器一致性(Y一致 N异常)
     */
    private String sensorConsistent;

    /**
     * 采集组件版本
     */
    private String captureVersion;

    /**
     * 设备风险摘要(JSON,不含明文标识)
     */
    private String deviceRiskSummary;

    /**
     * 设备标识缺失或采集版本不受支持原因
     */
    private String missingReason;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}
