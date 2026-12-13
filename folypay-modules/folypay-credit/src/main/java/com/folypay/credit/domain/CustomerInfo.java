package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;

import java.time.LocalDateTime;

/**
 * 自然人客户主档 customer_info(稳定, 证件号码唯一, 跨申请复用)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("customer_info")
public class CustomerInfo extends BaseEntity {

    /**
     * 自然人客户ID
     */
    @TableId(value = "customer_id")
    private Long customerId;

    /**
     * 证件类型(INE/CURP/RFC/PASSPORT/NSS)
     */
    private String documentType;

    /**
     * 证件号码(自然人唯一标识)
     */
    @EncryptField
    private String documentNumber;

    /**
     * 客户姓名
     */
    private String customerName;

    /**
     * CURP人口登记唯一码
     */
    @EncryptField
    private String curp;

    /**
     * RFC税号
     */
    private String rfc;

    /**
     * INE选举身份证号
     */
    private String ine;

    /**
     * 性别
     */
    private String gender;

    /**
     * 出生日期
     */
    private LocalDateTime birthday;

    /**
     * 国籍
     */
    private String nationality;

    /**
     * 出生州
     */
    private String birthState;

    /**
     * 婚姻状况
     */
    private String maritalStatus;

    /**
     * 赡养人数
     */
    private Integer dependents;

    /**
     * 学历
     */
    private String educationLevel;

    /**
     * 手机号(含+52)
     */
    @EncryptField
    private String mobile;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 语言偏好
     */
    private String lang;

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
