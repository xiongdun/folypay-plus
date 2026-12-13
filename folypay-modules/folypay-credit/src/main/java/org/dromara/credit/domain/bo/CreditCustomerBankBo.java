package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.CreditCustomerBank;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 进件银行账户业务对象 credit_customer_bank
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerBank.class, reverseConvertGenerate = false)
public class CreditCustomerBankBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long applyId;
    private Long customerId;
    private String documentType;
    private String documentNumber;
    private String customerName;
    private String clabe;
    private String bankCode;
    private String bankName;
    private String accountType;
    private String debitCardNo;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
