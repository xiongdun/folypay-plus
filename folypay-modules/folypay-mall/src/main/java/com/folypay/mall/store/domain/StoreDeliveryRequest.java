package com.folypay.mall.store.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 门店交付请求及跨系统恢复状态。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("store_delivery_request")
public class StoreDeliveryRequest extends BaseEntity {
    @TableId(value = "delivery_id")
    private Long deliveryId;
    private Long orderId;
    private Long storeId;
    private Long employeeId;
    private String deliveryRequestId;
    private Integer evidenceVersion;
    private String beforeStatus;
    private String currentStatus;
    private String loanRequestId;
    private String recoveryReason;
    @Version
    private Integer version;
}
