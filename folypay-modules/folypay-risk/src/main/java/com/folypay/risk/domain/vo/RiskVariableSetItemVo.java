package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskVariableSetItem;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险变量集明细视图对象 risk_variable_set_item。
 */
@Data
@AutoMapper(target = RiskVariableSetItem.class)
public class RiskVariableSetItemVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变量集明细ID */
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
