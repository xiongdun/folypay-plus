package com.folypay.mall.domain.bo;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 分期合同签署请求
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppInstallmentContractSignBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 签署幂等请求号 */
    @NotBlank(message = "签署请求号不能为空")
    @Size(max = 64, message = "签署请求号过长")
    private String signRequestId;

    /** 待签合同ID */
    @NotNull(message = "合同ID不能为空")
    private Long contractId;

    /** 待签合同版本 */
    @NotNull(message = "合同版本不能为空")
    @Min(value = 1, message = "合同版本不合法")
    private Integer contractVersion;

    /** 签约凭证受控资源引用 */
    @NotBlank(message = "签约凭证引用不能为空")
    @Pattern(regexp = "^oss://credit/contract/[A-Za-z0-9/_\\-.]+$", message = "签约凭证必须为受控合同对象引用")
    private String evidenceResourceRef;

    /** 签约凭证SHA-256 */
    @NotBlank(message = "签约凭证SHA-256不能为空")
    @Pattern(regexp = "^[0-9a-fA-F]{64}$", message = "签约凭证SHA-256格式错误")
    private String evidenceSha256;
}
