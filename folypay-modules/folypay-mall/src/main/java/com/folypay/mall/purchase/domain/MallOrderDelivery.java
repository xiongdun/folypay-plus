package com.folypay.mall.purchase.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 通用商品交付登记、证据快照和客户确认事实。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_order_delivery")
public class MallOrderDelivery extends BaseEntity {

    @TableId(value = "delivery_id")
    private Long deliveryId;
    private String deliveryNo;
    private Long orderId;
    private String orderNo;
    private Long purchaseProcessId;
    private Long customerUserId;
    private Long storeId;
    private Long employeeId;
    private String requestId;
    private Long profileId;
    private String profileCode;
    private String profileType;
    private Integer profileVersion;
    private String recipientName;
    @EncryptField
    private String itemIdentifiersJson;
    @EncryptField
    private String evidenceRefsJson;
    private String vehicleVin;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private Boolean authorizationConfirmed;
    private String status;
    private LocalDateTime registeredAt;
    private Long customerConfirmedBy;
    private LocalDateTime confirmedAt;
    private LocalDateTime rejectedAt;
    private String rejectReason;
    @Version
    private Integer version;
    @TableLogic
    private String delFlag;
}
