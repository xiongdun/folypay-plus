package com.folypay.credit.domain.vo;

import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 对账人工操作审计投影。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CreditPaymentReconActionVo extends BaseEntity {
    private Long actionId;
    private Long diffId;
    private String actionType;
    private String operatorId;
    private String operatorRole;
    private String requestId;
    private String detail;
    private String result;
    private LocalDateTime actionTime;
}
