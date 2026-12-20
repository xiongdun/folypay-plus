package com.folypay.mall.api.domain.store;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Set;

/** 单订单、限动作、限时的公开上传会话视图。 */
@Data
public class RemoteStoreUploadSessionVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private boolean valid;
    private String orderNo;
    private Long orderId;
    private LocalDateTime expireAt;
    private Set<String> actions;
}
