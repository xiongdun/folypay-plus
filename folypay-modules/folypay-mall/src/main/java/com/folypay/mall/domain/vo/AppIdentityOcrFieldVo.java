package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/** OCR字段核对视图。 */
@Data
public class AppIdentityOcrFieldVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private String fieldName;
    private String fieldValue;
    private BigDecimal confidence;
}
