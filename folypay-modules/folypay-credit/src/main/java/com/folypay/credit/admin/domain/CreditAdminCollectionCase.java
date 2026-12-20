package com.folypay.credit.admin.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 催收领取案件。借据未分配或逾期解除后保留案件事实。
 */
@Data
@TableName("credit_admin_collection_case")
public class CreditAdminCollectionCase {

    @TableId(value = "case_id")
    private Long caseId;

    private Long loanContractId;

    private String status;

    private String ownerId;

    private String ownerName;

    private LocalDateTime assignedTime;

    private LocalDateTime nextFollowTime;

    @Version
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
