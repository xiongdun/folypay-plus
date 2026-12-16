package com.folypay.risk.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 决策证据分层存储与留存配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "risk.evidence")
public class RiskEvidenceProperties {

    /** 超过该 UTF-8 字节数的请求、快照和模型输入写入 OSS。 */
    private int largePayloadThresholdBytes = 64 * 1024;

    /** 大报文及归档证据 AES 密钥，必须为 16/24/32 位，不允许提供默认密钥。 */
    private String encryptionKey;

    /** common-oss 中登记的对象存储配置键。 */
    private String ossConfigKey = "risk";

    /** 默认在线留存天数。 */
    private long onlineDays = 180L;

    /** 从业务决策时点起计算的总留存天数。 */
    private long retentionDays = 3650L;

    /** 单次归档任务最大处理量。 */
    private int archiveBatchSize = 100;
}
