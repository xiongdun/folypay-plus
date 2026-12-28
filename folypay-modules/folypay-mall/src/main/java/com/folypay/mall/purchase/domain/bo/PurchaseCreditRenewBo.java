package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/** 客户本人重新获取当前过期且可重出的授信方案。 */
@Data
public class PurchaseCreditRenewBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64)
    private String requestId;
    @NotNull(message = "当前方案ID不能为空")
    private Long offerId;
    @NotNull(message = "当前方案版本不能为空")
    private Integer offerVersion;
}
