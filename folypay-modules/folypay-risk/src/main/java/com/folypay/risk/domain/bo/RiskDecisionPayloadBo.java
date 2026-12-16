package com.folypay.risk.domain.bo;

import com.folypay.risk.domain.RiskDecisionPayload;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 风险决策报文证据业务对象 risk_decision_payload。
 */
@Data
@AutoMapper(target = RiskDecisionPayload.class, reverseConvertGenerate = false)
public class RiskDecisionPayloadBo implements Serializable {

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
    /** 查询参数 */
    private Map<String, Object> params = new HashMap<>();
}
