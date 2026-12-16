package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险变量版本 risk_variable_version。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_variable_version")
public class RiskVariableVersion extends BaseEntity {

    /** 变量版本ID */
    @TableId(value = "variable_version_id")
    private Long variableVersionId;
    /** 变量ID */
    private Long variableId;
    /** 变量版本号 */
    private String versionNo;
    /** 来源类型 */
    private String sourceType;
    /** 来源编码 */
    private String sourceCode;
    /** 数据类型 */
    private String dataType;
    /** 数值总精度 */
    private Integer numericPrecision;
    /** 数值小数位 */
    private Integer numericScale;
    /** 受约束的计算口径(JSON) */
    private String calcLogic;
    /** 统计窗口类型 */
    private String windowType;
    /** 统计窗口长度 */
    private Integer windowValue;
    /** 窗口单位 */
    private String windowUnit;
    /** 计算引擎版本 */
    private String engineVersion;
    /** 在线实现哈希 */
    private String onlineImplHash;
    /** 离线实现哈希 */
    private String offlineImplHash;
    /** 离在线允许误差 */
    private BigDecimal consistencyTolerance;
    /** 空值率护栏 */
    private BigDecimal nullRateThreshold;
    /** 数据新鲜度护栏(毫秒) */
    private Long freshnessThresholdMs;
    /** 分布漂移护栏 */
    private BigDecimal driftThreshold;
    /** 批准的缺失路径 */
    private String missingPolicy;
    /** 批准的缺失默认值 */
    private String defaultValue;
    /** 版本状态 */
    private String versionStatus;
    /** 验证状态 */
    private String validationStatus;
    /** 验证报告(JSON) */
    private String validationReport;
    /** 生效时间 */
    private LocalDateTime effectiveTime;
    /** 失效时间 */
    private LocalDateTime expireTime;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
