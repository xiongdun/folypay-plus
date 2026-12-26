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
 * 名单机构维表 risk_list_institution_dim。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_list_institution_dim")
public class RiskListInstitutionDim extends BaseEntity {

    @TableId(value = "institution_id")
    private Long institutionId;

    private String institutionCode;

    private String institutionName;

    /** 机构层级(HEAD/MID/TAIL/UNKNOWN 等) */
    private String institutionLevel;

    /** 机构类型(BANK FINTECH CREDIT_BUREAU RETAIL_CREDIT UNION 等) */
    private String institutionType;

    private String countryCode;

    /** 机构可信度(0-1) */
    private BigDecimal credibilityScore;

    /** 维度状态(ACTIVE/INACTIVE) */
    private String dimStatus;

    private LocalDateTime effectiveTime;

    private LocalDateTime expireTime;

    private Integer versionNo;

    private String remark;

    @TableLogic
    private String delFlag;
}
