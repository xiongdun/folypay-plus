package org.dromara.credit.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.common.sensitive.annotation.Sensitive;
import org.dromara.common.sensitive.core.SensitiveStrategy;
import org.dromara.credit.domain.CreditCustomerDocument;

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

    @Sensitive(strategy = SensitiveStrategy.ID_CARD, perms = "credit:customer:edit")
    private String documentNumber;

    @Sensitive(strategy = SensitiveStrategy.CHINESE_NAME, perms = "credit:customer:edit")
    private String customerName;

    private String docType;
    private String fileUrl;
    private String ocrResult;
    private BigDecimal qualityScore;
    private String antiFakeResult;
    private LocalDateTime createTime;

}
