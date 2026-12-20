package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 按渠道、商户、业务时区和交易类型冻结口径的每日对账批次。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_payment_recon_batch")
public class CreditPaymentReconBatch extends BaseEntity {

    @TableId(value = "batch_id")
    private Long batchId;
    private String batchNo;
    private String channel;
    private String provider;
    private String merchantId;
    private LocalDate businessDate;
    private String timezone;
    private String paymentType;
    /** RUNNING/READY_FOR_REVIEW/COMPLETED/FAILED。 */
    private String status;
    private String channelFileRef;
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
    @Version
    private Integer version;
    private String errorMessage;
    private String remark;
}
