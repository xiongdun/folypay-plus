package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** 由申请与产品事实生成的可选分期方案。 */
@Data
public class RemoteInstallmentPlanVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String planId;
    private Integer planVersion;
    private String status;
    private BigDecimal amount;
    private Integer term;
    private BigDecimal interestRate;
    private BigDecimal feeAmount;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private String currency;
    /** 兼容旧客户端的无偏移时间，新客户端应使用 expireAt。 */
    private LocalDateTime expireTime;
    /** 当前动作的绝对截止时间，已确认方案为签署截止时间。 */
    private OffsetDateTime expireAt;
    /** 原方案确认截止时间，保留用于核对和审计。 */
    private OffsetDateTime confirmBefore;
    /** 客户确认后独立签署截止时间；尚未确认时为空。 */
    private OffsetDateTime signBefore;
    private List<RemoteRepayScheduleVo> repaymentPreview = new ArrayList<>();
}
