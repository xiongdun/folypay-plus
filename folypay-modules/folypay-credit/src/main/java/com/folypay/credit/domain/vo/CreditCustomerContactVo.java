package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerContact;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 进件联系人视图对象 credit_customer_contact
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerContact.class)
public class CreditCustomerContactVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String documentNumber;

    private String customerName;

    private String contactRole;

    private String firstName;

    private String paternalSurname;

    private String maternalSurname;

    private String relationship;

    @Sensitive(strategy = SensitiveStrategy.PHONE, perms = "credit:customer:sensitive")
    private String mobile;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String alternatePhone;

    private Integer yearsKnown;

    private String informedFlag;

    private String existingCustomerFlag;

    private String maritalRegime;

    private LocalDateTime createTime;

}
