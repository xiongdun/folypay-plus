package com.folypay.mall.purchase.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 流程订单创建请求与订单的幂等映射。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_purchase_order_request")
public class MallPurchaseOrderRequest extends BaseEntity {

    @TableId(value = "request_pk")
    private Long requestPk;
    private String requestId;
    private Long processId;
    private Long employeeId;
    private Long orderId;
    private String payloadHash;
}
