package com.folypay.risk.domain.vo;

import com.folypay.risk.domain.RiskYDef;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 风险Y定义视图对象。 */
@Data
@AutoMapper(target = RiskYDef.class)
public class RiskYDefVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** Y定义ID */ private Long yDefId;
    /** Y定义编码 */ private String yCode;
    /** Y定义名称 */ private String yName;
    /** 版本号 */ private String versionNo;
    /** 业务定义 */ private String businessDefinition;
    /** 结构化定义 */ private String definitionJson;
    /** 观察期天数 */ private Integer observationDays;
    /** 表现期天数 */ private Integer performanceDays;
    /** 好客户定义 */ private String goodDefinition;
    /** 坏客户定义 */ private String badDefinition;
    /** 不确定样本定义 */ private String indeterminateDefinition;
    /** 成熟失效规则 */ private String maturityRule;
    /** 状态 */ private String yStatus;
    /** 备注 */ private String remark;
    /** 创建者 */ private Long createBy;
    /** 创建时间 */ private LocalDateTime createTime;
    /** 更新者 */ private Long updateBy;
    /** 更新时间 */ private LocalDateTime updateTime;
}
