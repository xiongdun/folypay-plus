package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 自动催收触达任务 credit_collection_contact_task。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_collection_contact_task")
public class CreditCollectionContactTask extends BaseEntity {
    @TableId("task_id")
    private Long taskId;
    private String taskNo;
    private String requestNo;
    private Long caseId;
    private Long loanContractId;
    private Long customerId;
    private String channel;
    private String recipientHash;
    @EncryptField
    private String recipientValue;
    private String recipientMasked;
    private String templateCode;
    private String content;
    private String timezone;
    private LocalDateTime scheduledTime;
    private String taskStatus;
    private Integer attemptCount;
    private LocalDateTime lastAttemptTime;
    private String externalRequestNo;
    private String externalMessageId;
    private String receiptStatus;
    private String receiptCode;
    private String receiptMessage;
    private LocalDateTime receiptTime;
    private String delayReason;
    private String stopReason;
    private String payloadJson;
    private String remark;
    @TableLogic
    private String delFlag;
}
