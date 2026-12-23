package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/** 客户取消流程内未成功订单尝试或关闭无成交流程。 */
@Data
public class PurchaseCancelBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64)
    private String requestId;
    @Size(max = 500)
    private String reason;
}
