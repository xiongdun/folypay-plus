package com.folypay.credit.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/** 首付、放款或还款统一支付交易创建命令。 */
@Data
public class PaymentCreateBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String paymentType;
    private String businessRequestNo;
    private String businessNo;
    private Long businessId;
    private Long customerId;
    private Long creditContractId;
    private Long loanApplyId;
    private Long loanContractId;
    private Long repayApplyId;
    private Integer periodNo;
    private String mallOrderNo;
    private BigDecimal amount;
    private String currency;
    /** 可不传；由已启用且支持该业务类型的路由确定。 */
    private String channel;
    /** 仅受控重试传入；必须与新的业务请求号一起使用。 */
    private Long retryOfOrderId;
    /** 仅运行时传给放款渠道的收款账户，不落支付表、日志或Outbox。 */
    private String settlementClabe;
}
