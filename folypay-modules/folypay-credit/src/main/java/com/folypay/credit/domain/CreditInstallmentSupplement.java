package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 客户补件提交事实及原风险决策关联。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_installment_supplement")
public class CreditInstallmentSupplement extends BaseEntity {
    @TableId(value = "supplement_id")
    private Long supplementId;
    private String requestId;
    private Long applyId;
    private String mallOrderNo;
    private Long customerId;
    private Long riskDecisionId;
    private String itemCode;
    @EncryptField
    private String contentJson;
    @EncryptField
    private String evidenceRefsJson;
    private String requestHash;
    private String receiptNo;
    /** PROCESSING/SUCCESS/UNKNOWN/REJECTED。 */
    private String status;
    private Long reassessmentDecisionId;
    private String reassessmentRequestId;
    private String riskResult;
    private String reviewStatus;
    private String resultMessage;
    private LocalDateTime submittedTime;
    @Version
    private Integer version;
}
