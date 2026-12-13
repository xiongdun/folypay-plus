package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;

/**
 * 进件地址信息 credit_customer_address(业务级, 1:N)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_address")
public class CreditCustomerAddress extends BaseEntity {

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
     * 地址类型(HOME住址 WORK工作地址)
     */
    private String addressType;

    /**
     * 州
     */
    private String state;

    /**
     * 市/区
     */
    private String municipality;

    /**
     * 社区
     */
    private String colonia;

    /**
     * 街道
     */
    private String street;

    /**
     * 门牌号(外)
     */
    private String numExterior;

    /**
     * 门牌号(内)
     */
    private String numInterior;

    /**
     * 邮编CP
     */
    private String postalCode;

    /**
     * 参考地标
     */
    private String reference;

    /**
     * 居住年限
     */
    private Integer yearsAtAddress;

    /**
     * 房屋性质
     */
    private String residenceType;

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
