package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerGuarantor;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 进件担保人视图对象 credit_customer_guarantor
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerGuarantor.class)
public class CreditCustomerGuarantorVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String documentNumber;

    private String customerName;

    private String guarantorRole;

    private Long guarantorCustomerId;

    private String guarantorDocumentType;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String guarantorDocumentNumber;

    private String guarantorCustomerName;

    private String relationship;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String guarantorMobile;

    private BigDecimal monthlyIncome;

    private String consentStatus;

    private Long consentId;

    private LocalDateTime createTime;

}
