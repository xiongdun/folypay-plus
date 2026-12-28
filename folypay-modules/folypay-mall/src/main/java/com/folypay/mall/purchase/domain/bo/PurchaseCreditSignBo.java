package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/** 客户本人签署已确认核准方案对应的合同版本。 */
@Data
public class PurchaseCreditSignBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64)
    private String requestId;
    @NotNull(message = "核准方案ID不能为空")
    private Long offerId;
    @NotNull(message = "核准方案版本不能为空")
    private Integer offerVersion;
    @NotNull(message = "合同ID不能为空")
    private Long contractId;
    @NotNull(message = "合同版本不能为空")
    private Integer contractVersion;
    @NotBlank(message = "签署证据不能为空")
    private String evidenceResourceRef;
    @NotBlank(message = "签署证据摘要不能为空")
    private String evidenceSha256;
    @NotNull(message = "合同阅读确认不能为空")
    private Boolean contractReadConfirmed;
    @NotBlank(message = "已阅读合同摘要不能为空")
    private String contractContentSha256;
}
