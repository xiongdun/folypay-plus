package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskVariableVersion;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 风险变量版本视图对象 risk_variable_version。
 */
@Data
@AutoMapper(target = RiskVariableVersion.class)
public class RiskVariableVersionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变量版本ID */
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
