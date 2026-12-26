package com.folypay.credit.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 设备指纹与环境信号配置；默认关闭，访问凭证与哈希密钥仅允许通过环境变量注入。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
@Component
@ConfigurationProperties(prefix = "credit.device")
public class CreditDeviceProperties {

    /** 设备指纹接收与查询总开关，默认关闭。 */
    private boolean enabled;

    /** 设备指纹供应商标识；SDK 表示仅接收客户端 SDK 生成标识。 */
    private String provider;

    /** 供应商服务地址。 */
    private String baseUrl;

    /** 供应商访问凭证标识，仅允许环境变量注入。 */
    private String apiKey;

    /** 供应商访问密钥，仅允许环境变量注入。 */
    private String apiSecret;

    /** 设备标识哈希密钥，仅允许环境变量注入。 */
    private String hashKey;

    /** 设备标识哈希密钥版本。 */
    private String hashKeyVersion;

    /** 最低要求的采集 SDK 版本，低于该版本记录缺失原因。 */
    private String requiredSdkVersion;

    /** 设备证据保留天数。 */
    private long retentionDays = 180;

    /** 是否启用本地模拟设备数据；生产环境禁止启用。 */
    private boolean mockEnabled;

    /** 设备标识缺失或采集版本不受支持时是否要求补采。 */
    private boolean requireRecaptureOnMissing = true;
}
