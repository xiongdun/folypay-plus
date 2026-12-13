package com.folypay.credit.api.domain.apply;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * 进件客户基本信息(自然人主档要素)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class CustomerBasicInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 证件类型(INE/CURP/RFC/PASSPORT/NSS)
     */
    @NotBlank(message = "证件类型不能为空")
    private String documentType;

    /**
     * 证件号码(自然人唯一标识)
     */
    @NotBlank(message = "证件号码不能为空")
    private String documentNumber;

    /**
     * 客户姓名
     */
    @NotBlank(message = "客户姓名不能为空")
    private String customerName;

    /**
     * CURP人口登记唯一码
     */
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
    private LocalDate birthday;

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
    @NotBlank(message = "手机号不能为空")
    private String mobile;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 语言偏好(es/en)
     */
    private String lang;

}
