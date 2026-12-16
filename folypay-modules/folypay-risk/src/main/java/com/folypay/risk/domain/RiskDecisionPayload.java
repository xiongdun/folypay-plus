package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险决策报文证据 risk_decision_payload。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_decision_payload")
public class RiskDecisionPayload extends BaseEntity {

    /** 报文证据ID */
    @TableId(value = "payload_id")
    private Long payloadId;
    /** 决策ID */
    private Long decisionId;
    /** 报文类型 */
    private String payloadType;
    /** 技术尝试序号 */
    private Integer attemptNo;
    /** 报文模式版本 */
    private String schemaVersion;
    /** 报文格式 */
    private String payloadFormat;
    /** 必要摘要或小型加密报文 */
    @EncryptField
    private String payloadSummary;
    /** 存储类型(DB/OSS) */
    private String storageType;
    /** 大型加密报文URI */
    private String payloadUri;
    /** 报文SHA-256哈希 */
    private String payloadHash;
    /** 加密标志(Y/N) */
    private String encryptionFlag;
    /** 数据密级 */
    private String sensitiveLevel;
    /** 留存截止时间 */
    private LocalDateTime retentionUntil;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
