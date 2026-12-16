package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 风险决策完整证据归档表 risk_decision_archive。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_decision_archive")
public class RiskDecisionArchive extends BaseEntity {

    /** 决策ID，全局唯一且作为归档主键。 */
    @TableId("decision_id")
    private Long decisionId;
    /** 原决策场景。 */
    private String sceneCode;
    /** 原请求流水号，与场景共同保持业务唯一性。 */
    private String requestId;
    /** 按原业务决策时点确定的归档月份(YYYY-MM)。 */
    private String archiveMonth;
    /** 原业务决策时点。 */
    private LocalDateTime originalDecisionTime;
    /** 完整证据快照的 AES 密文。 */
    private String archivePayload;
    /** 完整证据快照明文 SHA-256。 */
    private String payloadHash;
    /** 加密标志，固定为 Y。 */
    private String encryptionFlag;
    /** 数据密级。 */
    private String sensitiveLevel;
    /** 归档时间。 */
    private LocalDateTime archiveTime;
    /** 总留存截止时间。 */
    private LocalDateTime retentionUntil;
    /** 备注。 */
    private String remark;
    /** 删除标志。 */
    @TableLogic
    private String delFlag;
}
