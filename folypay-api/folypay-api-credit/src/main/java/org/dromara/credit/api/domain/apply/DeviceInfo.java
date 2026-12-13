package org.dromara.credit.api.domain.apply;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 进件设备/行为信息
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class DeviceInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 设备指纹
     */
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
     * 操作系统(Android/iOS)
     */
    private String os;

    /**
     * 操作系统版本
     */
    private String osVersion;

    /**
     * IMEI
     */
    private String imei;

    /**
     * IDFA(iOS广告标识)
     */
    private String idfa;

    /**
     * GAID(Android广告标识)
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
     * SIM运营商(telcel/movistar/AT&T)
     */
    private String simOperator;

    /**
     * App版本
     */
    private String appVersion;

    /**
     * 是否root/越狱
     */
    private Boolean rooted;

    /**
     * 是否模拟器
     */
    private Boolean emulator;

    /**
     * 网络类型(wifi/4g)
     */
    private String networkType;

}
