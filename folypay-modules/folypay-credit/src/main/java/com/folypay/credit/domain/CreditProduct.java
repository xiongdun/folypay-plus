package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 信贷产品配置表 credit_product
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_product")
public class CreditProduct extends BaseEntity {

    /**
     * 产品ID
     */
    @TableId(value = "product_id")
    private Long productId;

    /**
     * 产品编码
     */
    private String productCode;

    /**
     * 产品名称
     */
    private String productName;

    /**
     * 西班牙语产品名
     */
    private String productNameEs;

    /**
     * 产品类型
     */
    private String productType;

    /**
     * 币种
     */
    private String currency;

    /**
     * 额度模式
     */
    private String creditMode;

    /**
     * 最小授信额度
     */
    private BigDecimal minAmount;

    /**
     * 最大授信额度
     */
    private BigDecimal maxAmount;

    /**
     * 最小期限(期数)
     */
    private Integer minTerm;

    /**
     * 最大期限(期数)
     */
    private Integer maxTerm;

    /**
     * 期限单位
     */
    private String termUnit;

    /**
     * 年利率(小数)
     */
    private BigDecimal interestRate;

    /**
     * CAT总年化成本
     */
    private BigDecimal catRate;

    /**
     * 逾期罚息年利率
     */
    private BigDecimal overdueRate;

    /**
     * 滞纳金(固定)
     */
    private BigDecimal lateFee;

    /**
     * 税率(IVA)
     */
    private BigDecimal taxRate;

    /**
     * 服务/手续费率
     */
    private BigDecimal feeRate;

    /**
     * 还款方式
     */
    private String repayMethod;

    /**
     * 支持还款渠道
     */
    private String supportChannels;

    /**
     * 宽限期(天)
     */
    private Integer graceDays;

    /**
     * 产品生效日
     */
    private LocalDateTime effectiveDate;

    /**
     * 产品失效日
     */
    private LocalDateTime expireDate;

    /**
     * 产品状态
     */
    private String bizStatus;

    /**
     * 最终风险通过后是否允许自动授信生效(Y/N,默认N)
     */
    private String riskAutoGrant;

    /**
     * 当前生效风险配置版本ID
     */
    private Long currentRiskConfigId;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}
