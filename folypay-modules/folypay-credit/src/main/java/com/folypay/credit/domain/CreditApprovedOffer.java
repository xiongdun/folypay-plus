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
    /** 新方案有效期所用的业务时区；历史空值按部署系统时区解释。 */
    private String validUntilZone;
    /** 客户确认后独立计算的签署截止时间；历史已确认方案可为空。 */
    private LocalDateTime signValidUntil;
    private String acceptedRequestId;
    private LocalDateTime acceptedAt;
    private String signedRequestId;
    private LocalDateTime signedAt;
    private Long contractId;
    private Integer contractVersion;
    private LocalDateTime replacedAt;
    /** 风险等级 */
    private String riskGrade;
    /** 风险处置码 */
    private String dispositionCode;
    /** 风险决策ID */
    private Long riskDecisionId;
    /** 风险建议额度 */
    private BigDecimal riskSuggestAmount;
    /** 风险建议期限 */
    private Integer riskSuggestTerm;
    /** 风险建议利率 */
    private BigDecimal riskSuggestRate;
    /** 客户可见文案键 */
    private String customerMessageKey;
    /** 采用的产品风险配置版本ID */
    private Long riskConfigId;
    /** 采用的产品风险配置版本号 */
    private Integer riskConfigVersion;
    /** 重算后的 CAT 总年化成本 */
    private BigDecimal catRate;
    /** CAT 计算口径版本 */
    private String catCalcVersion;
    /** 最早可放款时间 */
    private LocalDateTime earliestDisburseTime;
    /** 低额试放标志 */
    private String trialFlag;
    /** 首付金额 */
    private BigDecimal downPaymentAmount;
    /** 首付比例 */
    private BigDecimal downPaymentRate;
}
