package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.CreditCustomerDocument;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * 进件影像/证件资料业务对象 credit_customer_document
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerDocument.class, reverseConvertGenerate = false)
public class CreditCustomerDocumentBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long applyId;
    private Long customerId;
    private String documentType;
    private String documentNumber;
    private String customerName;
    private String docType;
    private String fileUrl;
    private String ocrResult;
    private BigDecimal qualityScore;
    private String antiFakeResult;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
