package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 进件联系人 credit_customer_contact(推荐人/配偶, 业务级, 1:N)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_contact")
public class CreditCustomerContact extends BaseEntity {

    @TableId(value = "id")
    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    @EncryptField
    private String documentNumber;

    private String customerName;

    /** 类别(PERSONAL_REFERENCE推荐人 SPOUSE配偶) */
    private String contactRole;

    private String firstName;

    private String paternalSurname;

    private String maternalSurname;

    private String relationship;

    @EncryptField
    private String mobile;

    @EncryptField
    private String alternatePhone;

    private Integer yearsKnown;

    /** 推荐人是否已被告知(0否 1是) */
    private String informedFlag;

    /** 是否本平台存量客户(0否 1是) */
    private String existingCustomerFlag;

    /** 婚姻财产制(仅配偶) */
    private String maritalRegime;

    private String remark;

    @TableLogic
    private String delFlag;

}
