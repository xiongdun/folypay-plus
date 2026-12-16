package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerConsent;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.time.LocalDateTime;

/**
 * 进件授权记录视图对象 credit_customer_consent
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerConsent.class, reverseConvertGenerate = false)
public class CreditCustomerConsentBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    private String documentNumber;

    private String customerName;

    private String consentType;

    private String noticeVersion;

    private String consentMethod;

    private String evidence;

    private LocalDateTime consentTime;

    private LocalDateTime revokedTime;

    private String ip;

    private String deviceId;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
