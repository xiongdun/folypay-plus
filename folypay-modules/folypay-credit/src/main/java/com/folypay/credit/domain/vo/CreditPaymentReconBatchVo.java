package com.folypay.credit.domain.vo;

import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 对账批次只读投影。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CreditPaymentReconBatchVo extends BaseEntity {
    private Long batchId;
    private String batchNo;
    private String channel;
    private String provider;
    private String merchantId;
    private LocalDate businessDate;
    private String timezone;
    private String paymentType;
    private String status;
    private String channelVersion;
    private String localSnapshotHash;
    private String channelSnapshotHash;
    private Integer localCount;
    private Integer channelCount;
    private Integer matchedCount;
    private Integer diffCount;
    private Integer unresolvedCount;
    private LocalDateTime startedTime;
    private LocalDateTime completedTime;
    private String errorMessage;
}
