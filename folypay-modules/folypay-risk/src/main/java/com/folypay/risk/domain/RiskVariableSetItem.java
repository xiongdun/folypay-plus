package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 风险变量集明细 risk_variable_set_item。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_variable_set_item")
public class RiskVariableSetItem extends BaseEntity {

    /** 变量集明细ID */
    @TableId(value = "item_id")
    private Long itemId;
    /** 变量集ID */
    private Long variableSetId;
    /** 变量ID */
    private Long variableId;
    /** 固定的变量版本ID */
    private Long variableVersionId;
    /** 变量编码 */
    private String variableCode;
    /** 固定的变量版本 */
    private String variableVersion;
    /** 在规则或模型中的别名 */
    private String aliasName;
    /** 排序号 */
    private Integer sortNo;
    /** 必要变量标志(Y/N) */
    private String requiredFlag;
    /** 覆盖变量默认缺失路径 */
    private String missingPolicy;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
