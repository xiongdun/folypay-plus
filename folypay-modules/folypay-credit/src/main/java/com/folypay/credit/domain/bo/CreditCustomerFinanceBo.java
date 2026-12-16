package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerFinance;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.math.BigDecimal;

/**
 * 进件收入与负债视图对象 credit_customer_finance
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerFinance.class, reverseConvertGenerate = false)
public class CreditCustomerFinanceBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    private String documentNumber;

    private String customerName;

    private String financeType;

    private String category;

    private BigDecimal amount;

    private String frequency;

    private String institution;

    private BigDecimal balance;

    private Integer remainingTerm;

    private String proofType;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
