package com.folypay.credit.api.domain.apply;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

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

    /**
     * 是否使用代理/VPN网络
     */
    private Boolean proxy;

    /**
     * 是否检测到改机/多开/注入等篡改环境
     */
    private Boolean tampered;

    /**
     * 是否检测到 hook 框架
     */
    private Boolean hook;

    /**
     * 传感器数据是否一致(模拟器/群控常出现传感器缺失或不一致)
     */
    private Boolean sensorConsistent;

    /**
     * 设备采集组件版本
     */
    private String captureVersion;

    /**
     * 设备采集来源(SDK/H5/VENDOR)
     */
    private String captureSource;

    /**
     * 设备首次安装时间
     */
    private LocalDateTime installTime;

    /**
     * 设备最近活跃时间
     */
    private LocalDateTime lastActiveTime;

}
