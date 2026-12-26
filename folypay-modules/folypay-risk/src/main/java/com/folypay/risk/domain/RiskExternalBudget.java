package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 外部数据预算配额表 risk_external_budget。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_external_budget")
public class RiskExternalBudget extends BaseEntity {

    /** 预算记录ID */
    @TableId(value = "budget_id")
    private Long budgetId;
    /** 数据源编码 */
    private String datasourceCode;
    /** 周期类型(DAILY/MONTHLY) */
    private String periodType;
    /** 预算周期日期 */
    private LocalDate budgetDate;
    /** 场景编码 */
    private String sceneCode;
    /** 产品ID(0表示全部) */
    private Long productId;
    /** 调用配额上限(0不限额) */
    private Long quotaLimit;
    /** 已使用次数 */
    private Long usedCount;
    /** 成本预算上限 */
    private BigDecimal costLimit;
    /** 已发生成本 */
    private BigDecimal costAmount;
    /** 告警阈值比例 */
    private BigDecimal alertThreshold;
    /** 预算状态(ACTIVE/THROTTLED/EXCEEDED) */
    private String budgetStatus;
    /** 备注 */
    private String remark;
    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
