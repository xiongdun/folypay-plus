package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** credit 风险处置回执及同一请求号对账视图。 */
@Data
public class RemoteCreditActionVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String actionRequestId;
    private String receiptNo;
    /** SUCCESS/REJECTED/PROCESSING/FAILED */
    private String status;
    private String actionType;
    private String reason;
    private String lineStatus;
    private BigDecimal totalAmount;
    private BigDecimal availableAmount;
    private Long collectionRecordId;
    private String requestHash;
    private LocalDateTime finishedTime;
}
