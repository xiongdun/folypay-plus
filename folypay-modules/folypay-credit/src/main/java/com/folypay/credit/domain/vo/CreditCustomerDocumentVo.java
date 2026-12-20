package com.folypay.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.common.sensitive.annotation.Sensitive;
import com.folypay.common.sensitive.core.SensitiveStrategy;
import com.folypay.credit.domain.CreditCustomerDocument;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 进件影像/证件资料视图对象 credit_customer_document
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerDocument.class)
public class CreditCustomerDocumentVo implements Serializable {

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

    private String docType;
    private String fileUrl;
    private String ocrResult;
    private BigDecimal qualityScore;
    private String antiFakeResult;
    private LocalDateTime createTime;

}
