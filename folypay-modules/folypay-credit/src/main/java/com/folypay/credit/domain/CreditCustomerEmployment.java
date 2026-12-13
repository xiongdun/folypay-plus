package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;

/**
 * 进件工作信息 credit_customer_employment(业务级, 每次进件快照)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_employment")
public class CreditCustomerEmployment extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "id")
    private Long id;

    /**
     * 授信申请ID
     */
    private Long applyId;

    /**
     * 自然人客户ID(冗余)
     */
    private Long customerId;

    /**
     * 证件类型(冗余)
     */
    private String documentType;

    /**
     * 证件号码(冗余)
     */
    @EncryptField
    private String documentNumber;

    /**
     * 客户姓名(冗余)
     */
    private String customerName;

    /**
     * 就业类型
     */
    private String employmentType;

    /**
     * 雇主名称
     */
    private String employerName;

    /**
     * 雇主RFC税号
     */
    private String employerRfc;

    /**
     * 职业
     */
    private String occupation;

    /**
     * 行业
     */
    private String industry;

    /**
     * 月收入
     */
    private BigDecimal monthlyIncome;

    /**
     * 收入证明类型
     */
    private String incomeProofType;

    /**
     * 工龄(月)
     */
    private Integer seniorityMonths;

    /**
     * 发薪频率
     */
    private String payFrequency;

    /**
     * 公司地址
     */
    private String companyAddress;

    /**
     * 公司电话
     */
    private String companyPhone;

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
