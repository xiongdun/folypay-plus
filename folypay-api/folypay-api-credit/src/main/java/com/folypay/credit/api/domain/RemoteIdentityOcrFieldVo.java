package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/** OCR字段及本次识别置信度。 */
@Data
public class RemoteIdentityOcrFieldVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 字段名，如documentType、documentNumber、customerName。 */
    private String fieldName;
    /** 本次OCR识别值，仅供归属申请的资料核对。 */
    private String fieldValue;
    /** 0到1之间的字段置信度。 */
    private BigDecimal confidence;
}
