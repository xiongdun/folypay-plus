package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerFinance;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 进件收入与负债视图对象 credit_customer_finance
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerFinance.class)
public class CreditCustomerFinanceVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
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

    private LocalDateTime createTime;

}
