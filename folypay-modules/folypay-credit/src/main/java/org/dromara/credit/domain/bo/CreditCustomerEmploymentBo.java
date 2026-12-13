package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.CreditCustomerEmployment;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * 进件工作信息业务对象 credit_customer_employment
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerEmployment.class, reverseConvertGenerate = false)
public class CreditCustomerEmploymentBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long applyId;
    private Long customerId;
    private String documentType;
    private String documentNumber;
    private String customerName;
    private String employmentType;
    private String employerName;
    private String employerRfc;
    private String occupation;
    private String industry;
    private BigDecimal monthlyIncome;
    private String incomeProofType;
    private Integer seniorityMonths;
    private String payFrequency;
    private String companyAddress;
    private String companyPhone;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
