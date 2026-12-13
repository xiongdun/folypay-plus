package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 进件收入与负债 credit_customer_finance(业务级, 1:N)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_finance")
public class CreditCustomerFinance extends BaseEntity {

    @TableId(value = "id")
    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    @EncryptField
    private String documentNumber;

    private String customerName;

    /** 类型(INCOME收入 OBLIGATION负债) */
    private String financeType;

    private String category;

    /** 收入金额或月供 */
    private BigDecimal amount;

    private String frequency;

    private String institution;

    private BigDecimal balance;

    private Integer remainingTerm;

    private String proofType;

    private String remark;

    @TableLogic
    private String delFlag;

}
