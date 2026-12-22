package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/** 客户明确预约到店或到店购买时的建单参数。 */
@Data
public class PurchaseProcessCreateBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64)
    private String requestId;

    @NotBlank(message = "入口类型不能为空")
    private String entryType;

    @NotNull(message = "目标门店不能为空")
    private Long targetStoreId;

    @NotNull(message = "意向商品不能为空")
    private Long targetGoodsId;

    @Size(max = 24)
    private String intendedPayType;
}
