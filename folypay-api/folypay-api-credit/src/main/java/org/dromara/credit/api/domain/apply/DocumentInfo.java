package org.dromara.credit.api.domain.apply;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 进件影像/证件资料信息
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class DocumentInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 影像类型(INE_FRONT INE_BACK CURP ADDRESS_PROOF INCOME_PROOF SELFIE BANK_CARD)
     */
    private String docType;

    /**
     * 文件URL(OSS)
     */
    private String fileUrl;

    /**
     * OCR识别结果(json)
     */
    private String ocrResult;

    /**
     * 影像质量分
     */
    private BigDecimal qualityScore;

    /**
     * 防伪校验结果
     */
    private String antiFakeResult;

}
