package com.folypay.mall.purchase.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/** 员工核验客户出示到店凭证的参数。 */
@Data
public class StoreVisitVerifyBo implements Serializable {

    @NotBlank(message = "到店凭证不能为空")
    @Size(max = 256)
    private String passCode;

    @NotBlank(message = "核验请求号不能为空")
    @Size(max = 64)
    private String requestId;
}
