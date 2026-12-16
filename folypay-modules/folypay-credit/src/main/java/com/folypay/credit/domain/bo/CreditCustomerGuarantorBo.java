package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerGuarantor;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.math.BigDecimal;

/**
 * 进件担保人视图对象 credit_customer_guarantor
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerGuarantor.class, reverseConvertGenerate = false)
public class CreditCustomerGuarantorBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    private String documentNumber;

    private String customerName;

    private String guarantorRole;

    private Long guarantorCustomerId;

    private String guarantorDocumentType;

    private String guarantorDocumentNumber;

    private String guarantorCustomerName;

    private String relationship;

    private String guarantorMobile;

    private BigDecimal monthlyIncome;

    private String consentStatus;

    private Long consentId;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
