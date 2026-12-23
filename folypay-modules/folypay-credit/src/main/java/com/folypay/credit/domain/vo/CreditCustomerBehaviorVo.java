package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerBehavior;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 进件行为数据摘要视图对象 credit_customer_behavior
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerBehavior.class)
public class CreditCustomerBehaviorVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long applyId;

    private Long customerId;

    private String documentType;

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:sensitive")
    private String documentNumber;

    private String customerName;

    private String behaviorType;

    private Integer recordCount;

    private String fileUrl;

    private String fileKey;

    private String fileHash;

    private Long fileSize;

    private Long consentId;

    private String source;

    private LocalDateTime createTime;

}
