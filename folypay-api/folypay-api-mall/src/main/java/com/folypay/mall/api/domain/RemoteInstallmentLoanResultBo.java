package com.folypay.mall.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 分期用信(放款)结果回写
 *
 * @author xiongdun
 * @since 2026/12/18
 */
@Data
public class RemoteInstallmentLoanResultBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 商城订单编号
     */
    private String orderNo;

    /**
     * 借据编号(放款成功时生成)
     */
    private String billNo;

    /**
     * 用信结果(SUCCESS放款成功 FAILED放款失败)
     */
    private String result;

    /**
     * 提示信息
     */
    private String message;

}
