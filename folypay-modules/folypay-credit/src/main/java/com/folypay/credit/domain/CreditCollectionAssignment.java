package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 催收案件分派记录 credit_collection_assignment。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_collection_assignment")
public class CreditCollectionAssignment extends BaseEntity {
    @TableId("assignment_id")
    private Long assignmentId;
    private Long caseId;
    private String assignmentType;
    private String fromOwnerId;
    private String fromQueueCode;
    private String toOwnerId;
    private String toQueueCode;
    private String toOwnerType;
    private String strategyVersion;
    private String reasonCode;
    private String reason;
    private String assignedBy;
    private LocalDateTime assignedTime;
    private String receiptNo;
    private String remark;
    @TableLogic
    private String delFlag;
}
