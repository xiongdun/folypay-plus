package com.folypay.mall.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 借据结清结果回写；商城仅把对应还款中订单推进为已完成。 */
@Data
public class RemoteInstallmentLoanSettledBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 商城订单编号 */
    private String orderNo;

    /** 借据编号 */
    private String billNo;

    /** 借据结清时间 */
    private LocalDateTime settledTime;

    /** 提示信息 */
    private String message;
}
