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
 * 特征离线计算快照表 risk_feature_value。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_feature_value")
public class RiskFeatureValue extends BaseEntity {

    /** 特征值ID */
    @TableId(value = "value_id")
    private Long valueId;
    /** 变量编码 */
    private String variableCode;
    /** 变量版本 */
    private String variableVersion;
    /** 主体类型 */
    private String subjectType;
    /** 主体哈希 */
    private String subjectHash;
    /** 观察时点 */
    private LocalDateTime observationTime;
    /** 可用时点 */
    private LocalDateTime availableTime;
    /** 窗口开始时间 */
    private LocalDateTime windowStartTime;
    /** 窗口结束时间 */
    private LocalDateTime windowEndTime;
    /** 数据类型 */
    private String dataType;
    /** 数值结果 */
    private BigDecimal valueNumber;
    /** 字符串结果 */
    private String valueString;
    /** 布尔结果 */
    private String valueBool;
    /** JSON结果 */
    private String valueJson;
    /** 窗口计数 */
    private Long countValue;
    /** 窗口日均值 */
    private BigDecimal avgPerDay;
    /** 自身历史基线 */
    private BigDecimal baselineValue;
    /** 相对基线偏离度 */
    private BigDecimal deviationRate;
    /** 质量状态 */
    private String qualityStatus;
    /** 缺失原因 */
    private String missingReason;
    /** 计算逻辑SHA-256 */
    private String calcLogicHash;
    /** 计算引擎版本 */
    private String engineVersion;
    /** 离线数据版本 */
    private String offlineDataVersion;
    /** 计算时间 */
    private LocalDateTime calcTime;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
