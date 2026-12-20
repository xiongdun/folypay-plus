package com.folypay.mall.store.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 一次性上传 ticket，数据库仅保存 SHA-256。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("store_upload_ticket")
public class StoreUploadTicket extends BaseEntity {
    @TableId(value = "ticket_id")
    private Long ticketId;
    private Long orderId;
    private Long storeId;
    private String ticketHash;
    private Integer generation;
    private String status;
    private LocalDateTime expireAt;
    private LocalDateTime redeemedAt;
}
