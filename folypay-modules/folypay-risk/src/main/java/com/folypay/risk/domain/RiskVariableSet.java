package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 风险变量集版本 risk_variable_set。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_variable_set")
public class RiskVariableSet extends BaseEntity {

    /** 变量集ID */
    @TableId(value = "variable_set_id")
    private Long variableSetId;
    /** 变量集编码 */
    private String setCode;
    /** 变量集名称 */
    private String setName;
    /** 变量集版本号 */
    private String versionNo;
    /** 用途(RULE/STRATEGY/MODEL) */
    private String purpose;
    /** 负责人用户ID */
    private Long ownerId;
    /** 版本状态 */
    private String versionStatus;
    /** 冻结变量集SHA-256哈希 */
    private String artifactHash;
    /** 变量集说明 */
    private String description;
    /** 备注 */
    private String remark;
    /** 删除标志(0存在 1删除) */
    @TableLogic
    private String delFlag;
}
