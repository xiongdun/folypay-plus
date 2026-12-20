package com.folypay.mall.store.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 代客下单稳定请求号与订单关联。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("store_order_request")
public class StoreOrderRequest extends BaseEntity {
    @TableId(value = "request_pk")
    private Long requestPk;
    private String requestId;
    private Long employeeId;
    private Long storeId;
    private Long orderId;
    private String source;
    private String payloadHash;
}
