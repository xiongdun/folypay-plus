package com.folypay.credit.api.domain.apply;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 进件联系人信息(推荐人/配偶)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class ContactInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 类别(PERSONAL_REFERENCE推荐人 SPOUSE配偶)
     */
    @NotBlank(message = "联系人类别不能为空")
    private String contactRole;

    /**
     * 名
     */
    @NotBlank(message = "联系人名不能为空")
    private String firstName;

    /**
     * 父姓
     */
    private String paternalSurname;

    /**
     * 母姓
     */
    private String maternalSurname;

    /**
     * 与客户的关系
     */
    private String relationship;

    /**
     * 手机号(含+52)
     */
    @NotBlank(message = "联系人手机号不能为空")
    private String mobile;

    /**
     * 备用电话
     */
    private String alternatePhone;

    /**
     * 认识年限
     */
    private Integer yearsKnown;

    /**
     * 推荐人是否已被告知其信息被提供
     */
    private Boolean informed;

    /**
     * 婚姻财产制(仅配偶)
     */
    private String maritalRegime;

}
