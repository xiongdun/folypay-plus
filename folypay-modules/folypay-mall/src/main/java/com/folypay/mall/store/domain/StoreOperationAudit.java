package com.folypay.mall.store.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 门店操作审计，detail 仅保存脱敏摘要。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("store_operation_audit")
public class StoreOperationAudit extends BaseEntity {
    @TableId(value = "audit_id")
    private Long auditId;
    private Long employeeId;
    private Long storeId;
    private Long orderId;
    private String requestId;
    private String action;
    private Integer evidenceVersion;
    private String beforeStatus;
    private String afterStatus;
    private String recoveryReason;
    private String detail;
}
