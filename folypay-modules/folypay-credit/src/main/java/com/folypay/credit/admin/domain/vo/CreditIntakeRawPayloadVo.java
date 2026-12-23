package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 受独立权限保护的进件原始报文视图。
 */
@Data
public class CreditIntakeRawPayloadVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private String seqNo;

    private String partnerReqNo;

    private String payload;

    private LocalDateTime receiveTime;
}
