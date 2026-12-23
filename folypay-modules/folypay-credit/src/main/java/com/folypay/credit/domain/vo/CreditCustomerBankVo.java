package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.credit.domain.CreditCustomerBank;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 进件银行账户视图对象 credit_customer_bank
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerBank.class)
public class CreditCustomerBankVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long applyId;
    private Long customerId;
    private String documentType;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String documentNumber;

    @Sensitive(strategy = SensitiveStrategy.CHINESE_NAME, perms = "credit:customer:sensitive")
    private String customerName;

    @Sensitive(strategy = SensitiveStrategy.BANK_CARD, perms = "credit:customer:sensitive")
    private String clabe;

    private String bankCode;
    private String bankName;
    private String accountType;

    @Sensitive(strategy = SensitiveStrategy.BANK_CARD, perms = "credit:customer:sensitive")
    private String debitCardNo;

    private LocalDateTime createTime;

}
