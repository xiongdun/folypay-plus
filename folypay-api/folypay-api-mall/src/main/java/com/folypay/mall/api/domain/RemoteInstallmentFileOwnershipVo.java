package com.folypay.mall.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 客户本人分期订单受控影像归属校验结果，只返回订单归属所需的最小标识。
 */
@Data
public class RemoteInstallmentFileOwnershipVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String mallOrderNo;

    /** 商城登录客户ID，也是授信草稿建立前影像的临时归属命名空间。 */
    private Long customerUserId;
}
