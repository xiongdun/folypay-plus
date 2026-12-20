package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.credit.domain.CustomerInfo;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自然人客户主档视图对象 customer_info
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CustomerInfo.class)
public class CustomerInfoVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 自然人客户ID
     */
    private Long customerId;

    /**
     * 证件类型
     */
    private String documentType;

    /**
     * 证件号码
     */
    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String documentNumber;

    /**
     * 客户姓名
     */
    @Sensitive(strategy = SensitiveStrategy.CHINESE_NAME, perms = "credit:customer:sensitive")
    private String customerName;

    /**
     * CURP人口登记唯一码
     */
    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String curp;

    /**
     * RFC税号
     */
    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String rfc;

    /**
     * INE选举身份证号
     */
    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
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
     * 手机号
     */
    @Sensitive(strategy = SensitiveStrategy.PHONE, perms = "credit:customer:sensitive")
    private String mobile;

    /**
     * 邮箱
     */
    @Sensitive(strategy = SensitiveStrategy.EMAIL, perms = "credit:customer:sensitive")
    private String email;

    /**
     * 语言偏好
     */
    private String lang;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

}
