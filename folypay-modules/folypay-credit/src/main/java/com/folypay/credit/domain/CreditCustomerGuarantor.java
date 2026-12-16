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
 * 进件担保人 credit_customer_guarantor(aval/obligado solidario/共同借款人, 业务级, 1:N)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_guarantor")
public class CreditCustomerGuarantor extends BaseEntity {

    @TableId(value = "id")
    private Long id;

    private Long applyId;

    /** 借款人客户ID(冗余) */
    private Long customerId;

    /** 借款人证件类型(冗余) */
    private String documentType;

    /** 借款人证件号码(冗余) */
    @EncryptField
    private String documentNumber;

    /** 借款人姓名(冗余) */
    private String customerName;

    /** 角色(AVAL OBLIGADO_SOLIDARIO COAPPLICANT) */
    private String guarantorRole;

    /** 担保人自然人主档ID */
    private Long guarantorCustomerId;

    private String guarantorDocumentType;

    @EncryptField
    private String guarantorDocumentNumber;

    private String guarantorCustomerName;

    private String relationship;

    @EncryptField
    private String guarantorMobile;

    private BigDecimal monthlyIncome;

    /** 授权状态(AUTHORIZED已授权 PENDING待补授权) */
    private String consentStatus;

    /** 担保人授权记录ID */
    private Long consentId;

    private String remark;

    @TableLogic
    private String delFlag;

}
