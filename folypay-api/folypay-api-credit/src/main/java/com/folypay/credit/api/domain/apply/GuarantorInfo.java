package com.folypay.credit.api.domain.apply;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 进件担保人信息(aval/obligado solidario/共同借款人)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class GuarantorInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 角色(AVAL OBLIGADO_SOLIDARIO COAPPLICANT)
     */
    @NotBlank(message = "担保人角色不能为空")
    private String guarantorRole;

    /**
     * 证件类型
     */
    @NotBlank(message = "担保人证件类型不能为空")
    private String documentType;

    /**
     * 证件号码
     */
    @NotBlank(message = "担保人证件号码不能为空")
    private String documentNumber;

    /**
     * 担保人姓名
     */
    @NotBlank(message = "担保人姓名不能为空")
    private String customerName;

    /**
     * 与借款人的关系
     */
    private String relationship;

    /**
     * 手机号(含+52)
     */
    private String mobile;

    /**
     * 月收入
     */
    private BigDecimal monthlyIncome;

    /**
     * 本人授权证据(签名/验证码编号等); 为空表示尚未取得本人授权
     */
    private String consentEvidence;

}
