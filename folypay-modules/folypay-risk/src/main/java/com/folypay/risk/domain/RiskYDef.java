package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 风险Y定义版本 risk_y_def。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_y_def")
public class RiskYDef extends BaseEntity {

    /** Y定义版本ID */
    @TableId(value = "y_def_id")
    private Long yDefId;
    /** Y定义编码 */
    private String yCode;
    /** Y定义名称 */
    private String yName;
    /** Y定义版本号 */
    private String versionNo;
    /** 业务定义 */
    private String businessDefinition;
    /** 结构化Y口径及排除规则(JSON) */
    private String definitionJson;
    /** 观察期(天) */
    private Integer observationDays;
    /** 表现期(天) */
    private Integer performanceDays;
    /** 好客户定义 */
    private String goodDefinition;
    /** 坏客户定义 */
    private String badDefinition;
    /** 不确定样本定义 */
    private String indeterminateDefinition;
    /** 标签成熟及失效规则(JSON) */
    private String maturityRule;
    /** 定义状态 */
    private String yStatus;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
