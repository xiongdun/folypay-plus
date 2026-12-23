package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 版本化核准方案及客户确认、签署关联。只有客户签署后合同才生效、额度才激活。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_approved_offer")
public class CreditApprovedOffer extends BaseEntity {
    @TableId(value = "offer_id")
    private Long offerId;
    private String offerNo;
    private Long applyId;
    private Long versionId;
    private Integer versionNo;
    private Integer offerVersion;
    private Long customerId;
    private Long productId;
    private String mallOrderNo;
    private BigDecimal approvedAmount;
    private Integer term;
    private BigDecimal interestRate;
    private BigDecimal feeAmount;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private String currency;
    private String repaymentPreviewJson;
    /** ACTIVE/CONFIRMED/SIGNED/EXPIRED/REPLACED。 */
    private String status;
    private LocalDateTime validUntil;
    private String acceptedRequestId;
    private LocalDateTime acceptedAt;
    private String signedRequestId;
    private LocalDateTime signedAt;
    private Long contractId;
    private Integer contractVersion;
    private LocalDateTime replacedAt;
}
