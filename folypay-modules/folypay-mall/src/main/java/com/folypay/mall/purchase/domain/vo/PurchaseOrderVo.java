package com.folypay.mall.purchase.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 流程发起订单后的业务回执，不复制支付或授信结论。 */
@Data
public class PurchaseOrderVo implements Serializable {

    private Long orderId;
    private String orderNo;
    private String processNo;
    private Long purchaseProcessId;
    private Long customerUserId;
    private Long storeId;
    private Long employeeId;
    private String payType;
    private String status;
    private BigDecimal totalAmount;
    private BigDecimal downPayment;
    private BigDecimal installmentAmount;
    private Integer installmentTerm;
    private String creditApplyNo;
    private String loanResultMessage;
}
