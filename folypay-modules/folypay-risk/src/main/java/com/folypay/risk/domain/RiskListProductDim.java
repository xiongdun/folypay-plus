package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 名单产品维表 risk_list_product_dim。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_list_product_dim")
public class RiskListProductDim extends BaseEntity {

    @TableId(value = "product_dim_id")
    private Long productDimId;

    private String productCode;

    private String productName;

    private Long institutionId;

    /** 产品类型(CASH SHORT_LOAN INSTALLMENT CREDIT_CARD REVOLVING) */
    private String productType;

    private Integer termMin;

    private Integer termMax;

    private Integer installmentCount;

    private String countryCode;

    private String dimStatus;

    private LocalDateTime effectiveTime;

    private LocalDateTime expireTime;

    private Integer versionNo;

    private String remark;

    @TableLogic
    private String delFlag;
}
