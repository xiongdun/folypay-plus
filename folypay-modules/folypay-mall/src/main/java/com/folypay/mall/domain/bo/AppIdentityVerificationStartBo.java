package com.folypay.mall.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 客户身份验证发起请求
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppIdentityVerificationStartBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 稳定验证请求号 */
    @NotBlank(message = "验证请求号不能为空")
    @Size(max = 64, message = "验证请求号过长")
    private String verificationRequestId;

    /** OCR/LIVENESS/FACE_MATCH */
    @NotBlank(message = "验证类型不能为空")
    @Pattern(regexp = "OCR|LIVENESS|FACE_MATCH", message = "验证类型不合法")
    private String verificationType;

    /** 受控资源对象引用,只接受oss://对象键 */
    private String evidenceResourceRef;

    /** 证据明文或规范化内容的SHA-256 */
    @Pattern(regexp = "^$|^[0-9a-fA-F]{64}$", message = "证据SHA-256格式错误")
    private String evidenceSha256;

    /** 当前证件版本指纹,证件变化后必须使用新请求号 */
    @Pattern(regexp = "^$|^[0-9a-fA-F]{64}$", message = "证件指纹格式错误")
    private String documentHash;
}
