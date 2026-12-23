package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/** 到店前修改目标门店或意向商品。 */
@Data
public class PurchaseTargetUpdateBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64)
    private String requestId;

    @NotNull(message = "目标门店不能为空")
    private Long targetStoreId;

    @NotNull(message = "意向商品不能为空")
    private Long targetGoodsId;
}
