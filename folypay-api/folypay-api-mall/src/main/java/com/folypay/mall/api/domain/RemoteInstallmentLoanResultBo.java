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
     * 用信请求编号
     */
    private String loanRequestId;

    /**
     * 用信申请编号
     */
    private String applyNo;

    /**
     * 借据编号(仅放款成功返回)
     */
    private String billNo;

    /**
     * 用信结果(ACCEPTED处理中 SUCCESS放款成功 REJECTED已拒绝)
     */
    private String result;

    /**
     * 提示信息
     */
    private String message;

}
