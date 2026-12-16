package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskVariableSet;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风险变量集版本视图对象 risk_variable_set。
 */
@Data
@AutoMapper(target = RiskVariableSet.class)
public class RiskVariableSetVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变量集ID */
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
