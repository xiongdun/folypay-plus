package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 人工核对、申请、批准与执行差异恢复的不可变操作审计。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_payment_recon_action")
public class CreditPaymentReconAction extends BaseEntity {

    @TableId(value = "action_id")
    private Long actionId;
    private Long diffId;
    /** COMPARE/REQUEST_RECOVERY/APPROVE/REJECT/EXECUTE。 */
    private String actionType;
    private String operatorId;
    private String operatorRole;
    private String requestId;
    private String detail;
    private String result;
    private LocalDateTime actionTime;
}
