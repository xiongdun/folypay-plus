package com.folypay.risk.domain.vo;

import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.risk.domain.RiskDecisionPayload;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险决策报文证据视图对象 risk_decision_payload。
 */
@Data
@AutoMapper(target = RiskDecisionPayload.class)
public class RiskDecisionPayloadVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 报文证据ID */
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
    @Sensitive(strategy = SensitiveStrategy.MASK_HIGH_SECURITY, perms = "risk:decision:sensitive")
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
    /** 创建部门 */
    private Long createDept;
    /** 创建者 */
    private Long createBy;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新者 */
    private Long updateBy;
    /** 更新时间 */
    private LocalDateTime updateTime;
}
