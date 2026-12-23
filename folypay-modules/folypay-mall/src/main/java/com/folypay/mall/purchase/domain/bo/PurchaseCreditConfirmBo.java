package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/** 客户本人确认当前授信核准方案版本。 */
@Data
public class PurchaseCreditConfirmBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64)
    private String requestId;
    @NotNull(message = "核准方案ID不能为空")
    private Long offerId;
    @NotNull(message = "核准方案版本不能为空")
    private Integer offerVersion;
}
