package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 每次外部渠道创建、查单、支付指令或撤销调用的技术尝试。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_payment_attempt")
public class CreditPaymentAttempt extends BaseEntity {

    @TableId(value = "attempt_id")
    private Long attemptId;
    private Long paymentOrderId;
    private Integer attemptNo;
    /** CREATE/QUERY/INSTRUCTION/CANCEL。 */
    private String operation;
    /** 外部调用稳定幂等键。 */
    private String requestNo;
    private String requestDigest;
    private String requestPayloadRef;
    private String responsePayloadRef;
    /** CALL_SUCCEEDED/CALL_FAILED/UNKNOWN；不代表资金成功。 */
    private String resultStatus;
    private String channelStatus;
    private String channelTradeNo;
    private String errorCode;
    private String errorMessage;
    private Integer httpStatus;
    private Long durationMs;
    private LocalDateTime occurredTime;
    private String remark;
    @TableLogic
    private String delFlag;
}
