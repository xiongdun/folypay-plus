package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/** 客户对线下收款或退款的确认/拒绝。 */
@Data
public class CollectionDecisionBo implements Serializable {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 128)
    private String requestId;
    @NotNull(message = "是否确认不能为空")
    private Boolean confirmed;
    @Size(max = 500)
    private String reason;
}
