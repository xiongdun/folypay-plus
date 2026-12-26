package com.folypay.credit.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 用信风险决策前置校验配置。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
@Component
@ConfigurationProperties(prefix = "credit.loan")
public class CreditLoanProperties {

    /** 用信最终风险通过后的决策有效期（分钟），默认30分钟。 */
    private long riskDecisionValidityMinutes = 30;

    /** 放款前是否复检客户状态（默认开启）。 */
    private boolean recheckCustomerStatus = true;
}
