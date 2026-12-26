package com.folypay.mall.purchase.domain.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** 客户本人流程订单查询响应，仅归属客户可读取取货码。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PurchaseOrderCustomerVo extends PurchaseOrderVo {

    private String pickupCode;
}
