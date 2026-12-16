package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskVariable;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险变量定义视图对象 risk_variable。
 */
@Data
@AutoMapper(target = RiskVariable.class)
public class RiskVariableVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变量ID */
    private Long variableId;
    /** 变量编码(唯一且不复用) */
    private String variableCode;
    /** 变量名称 */
    private String variableName;
    /** 业务定义 */
    private String businessDefinition;
    /** 数据类型 */
    private String dataType;
    /** 数值总精度 */
    private Integer numericPrecision;
    /** 数值小数位 */
    private Integer numericScale;
    /** 计量单位 */
    private String unit;
    /** 来源类型 */
    private String sourceType;
    /** 默认来源编码 */
    private String sourceCode;
    /** 责任人用户ID */
    private Long ownerId;
    /** 数据密级 */
    private String sensitiveLevel;
    /** 当前已发布版本 */
    private String currentVersion;
    /** 变量状态 */
    private String variableStatus;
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
