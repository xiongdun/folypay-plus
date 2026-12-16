package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险决策变量快照 risk_decision_feature。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_decision_feature")
public class RiskDecisionFeature extends BaseEntity {

    /** 变量快照ID */
    @TableId(value = "feature_id")
    private Long featureId;
    /** 决策ID */
    private Long decisionId;
    /** 技术尝试序号 */
    private Integer attemptNo;
    /** 变量ID */
    private Long variableId;
    /** 变量编码 */
    private String variableCode;
    /** 变量计算版本 */
    private String variableVersion;
    /** 变量集ID */
    private Long variableSetId;
    /** 变量集版本 */
    private String variableSetVersion;
    /** 数据类型 */
    private String dataType;
    /** 字符串或加密值 */
    @EncryptField
    private String valueString;
    /** 数值 */
    private BigDecimal valueNumber;
    /** 布尔值(Y/N) */
    private String valueBool;
    /** 时间值 */
    private LocalDateTime valueTime;
    /** 来源类型 */
    private String sourceType;
    /** 来源编码 */
    private String sourceCode;
    /** 业务发生时间 */
    private LocalDateTime eventTime;
    /** 数据可用时间 */
    private LocalDateTime availableTime;
    /** 变量计算时间 */
    private LocalDateTime calculateTime;
    /** 离线数据版本 */
    private String offlineDataVersion;
    /** 数据质量状态 */
    private String qualityStatus;
    /** 缺失原因 */
    private String missingReason;
    /** 必要变量标志(Y/N) */
    private String requiredFlag;
    /** 数据密级 */
    private String sensitiveLevel;
    /** 加密标志(Y/N) */
    private String encryptionFlag;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
