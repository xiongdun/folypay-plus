package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerVerification;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 进件验证结果视图对象 credit_customer_verification
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerVerification.class, reverseConvertGenerate = false)
public class CreditCustomerVerificationBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    private String documentNumber;

    private String customerName;

    private String checkType;

    private String result;

    private BigDecimal score;

    private String source;

    private String rawResponse;

    private LocalDateTime checkedTime;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
