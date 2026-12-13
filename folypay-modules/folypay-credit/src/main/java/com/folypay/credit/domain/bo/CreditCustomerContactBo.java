package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerContact;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 进件联系人视图对象 credit_customer_contact
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerContact.class, reverseConvertGenerate = false)
public class CreditCustomerContactBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    private String documentNumber;

    private String customerName;

    private String contactRole;

    private String firstName;

    private String paternalSurname;

    private String maternalSurname;

    private String relationship;

    private String mobile;

    private String alternatePhone;

    private Integer yearsKnown;

    private String informedFlag;

    private String existingCustomerFlag;

    private String maritalRegime;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
