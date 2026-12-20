package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 客户分期方案确认和合同签署的幂等事实。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_installment_command")
public class CreditInstallmentCommand extends BaseEntity {

    @TableId(value = "command_id")
    private Long commandId;
    private String requestId;
    /** PLAN_CONFIRM/CONTRACT_SIGN/CONTRACT_REVISION/CONSENT_REVOKE。 */
    private String commandType;
    private Long applyId;
    private String mallOrderNo;
    private Long customerId;
    private String consentType;
    private String planId;
    private Integer planVersion;
    private Long contractId;
    private Integer contractVersion;
    /** 修订前已签版本，仅CONTRACT_REVISION使用。 */
    private Integer previousContractVersion;
    private String revisionReason;
    private String evidenceResourceRef;
    private String evidenceSha256;
    private String requestHash;
    private String receiptNo;
    private String status;
    @Version
    private Integer version;
}
