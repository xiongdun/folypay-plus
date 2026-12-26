package com.folypay.credit.domain.vo;

import com.folypay.common.mybatis.core.domain.BaseEntity;
import com.folypay.credit.domain.CreditPaymentAttempt;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 支付技术尝试脱敏投影。 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = CreditPaymentAttempt.class)
public class CreditPaymentAttemptVo extends BaseEntity {
    private Long attemptId;
    private Long paymentOrderId;
    private Integer attemptNo;
    private String operation;
    private String requestNo;
    private String requestDigest;
    private String resultStatus;
    private String channelStatus;
    private String channelTradeNo;
    private String errorCode;
    private String errorMessage;
    private Integer httpStatus;
    private Long durationMs;
    private LocalDateTime occurredTime;
}
