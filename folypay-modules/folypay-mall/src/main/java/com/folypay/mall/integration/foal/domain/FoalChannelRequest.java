package com.folypay.mall.integration.foal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 本地渠道请求事实与外部结果，不承载本地订单或信贷副作用。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_foal_channel_request")
public class FoalChannelRequest extends BaseEntity {
    @TableId(value = "request_pk", type = IdType.ASSIGN_ID)
    private Long requestPk;
    private String requestId;
    private String operation;
    private String internalOrderNo;
    private String externalOrderNo;
    private String customerNo;
    private String storeNo;
    @EncryptField
    private String requestPayload;
    private String payloadHash;
    private String status;
    private Integer attemptCount;
    private String traceId;
    private Long costMs;
    private String errorCategory;
    private String recoveryStatus;
    private Integer channelStatus;
    private LocalDateTime eventTime;
    private LocalDateTime nextRetryTime;
    @Version
    private Integer version;
}
