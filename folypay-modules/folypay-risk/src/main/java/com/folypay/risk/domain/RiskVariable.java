package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 风险变量定义 risk_variable。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_variable")
public class RiskVariable extends BaseEntity {

    /** 变量ID */
    @TableId(value = "variable_id")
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
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
