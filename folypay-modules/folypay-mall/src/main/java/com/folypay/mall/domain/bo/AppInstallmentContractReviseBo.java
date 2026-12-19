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
 * 已签合同受控修订请求;不直接覆盖已签正文或签署事实。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppInstallmentContractReviseBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 修订幂等请求号 */
    @NotBlank(message = "修订请求号不能为空")
    @Size(max = 64, message = "修订请求号过长")
    private String revisionRequestId;

    /** 当前已签合同ID */
    @NotNull(message = "合同ID不能为空")
    private Long contractId;

    /** 当前已签合同版本,用于拒绝基于旧版本的修订 */
    @NotNull(message = "合同版本不能为空")
    @Min(value = 1, message = "合同版本不合法")
    private Integer contractVersion;

    /** 受控修订原因 */
    @NotBlank(message = "修订原因不能为空")
    @Size(max = 500, message = "修订原因过长")
    private String reason;

    /** 可选修订证据受控资源引用,与evidenceSha256成对出现 */
    @Pattern(regexp = "^oss://credit/contract/[A-Za-z0-9/_\\-.]+$", message = "修订证据必须为受控合同对象引用")
    private String evidenceResourceRef;

    /** 可选修订证据SHA-256,与evidenceResourceRef成对出现 */
    @Pattern(regexp = "^[0-9a-fA-F]{64}$", message = "修订证据SHA-256格式错误")
    private String evidenceSha256;
}
