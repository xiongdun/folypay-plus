package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/** 客户为本人全款订单创建线上收款交易。 */
@Data
public class OnlineCollectionCreateBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64)
    private String requestId;
    @NotBlank(message = "支付渠道不能为空")
    @Size(max = 32)
    private String channel;
}
