package com.folypay.credit.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 身份回调事件摘要，不包含加密报文正文。 */
@Data
public class CreditIdentityCallbackEventVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long eventPk;
    private String provider;
    private String eventKind;
    private String verificationRequestId;
    private String providerRequestId;
    private String status;
    private String errorCode;
    private LocalDateTime receivedTime;
    private LocalDateTime processedTime;
}
