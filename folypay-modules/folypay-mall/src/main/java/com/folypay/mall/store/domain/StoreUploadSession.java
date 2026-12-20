package com.folypay.mall.store.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 单订单、限动作的短时公开上传会话。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("store_upload_session")
public class StoreUploadSession extends BaseEntity {
    @TableId(value = "session_id")
    private Long sessionId;
    private Long ticketId;
    private Long orderId;
    private String sessionHash;
    private String status;
    private LocalDateTime expireAt;
    private String actions;
}
