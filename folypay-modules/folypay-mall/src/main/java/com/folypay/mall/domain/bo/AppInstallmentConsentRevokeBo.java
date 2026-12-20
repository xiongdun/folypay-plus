package com.folypay.mall.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 客户授权撤回请求
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppInstallmentConsentRevokeBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 撤回幂等请求号 */
    @NotBlank(message = "撤回请求号不能为空")
    @Size(max = 64, message = "撤回请求号过长")
    private String requestId;

    /** 撤回授权类型,例如PRIVACY_NOTICE/CREDIT_BURO/CONTACT_BOOK */
    @NotBlank(message = "授权类型不能为空")
    @Size(max = 32, message = "授权类型过长")
    private String consentType;
}
