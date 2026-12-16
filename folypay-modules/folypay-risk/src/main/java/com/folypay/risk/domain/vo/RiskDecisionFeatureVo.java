package com.folypay.risk.domain.vo;

import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.risk.domain.RiskDecisionFeature;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险决策变量快照视图对象 risk_decision_feature。
 */
@Data
@AutoMapper(target = RiskDecisionFeature.class)
public class RiskDecisionFeatureVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变量快照ID */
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
    @Sensitive(strategy = SensitiveStrategy.MASK_HIGH_SECURITY, perms = "risk:decision:sensitive")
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
