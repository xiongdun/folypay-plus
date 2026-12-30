package com.folypay.mall.evidence.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 单个订单影像项，只返回可用状态与短期预览地址，不暴露对象存储引用。 */
@Data
public class OrderEvidenceAssetVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String category;

    private String code;

    /** AVAILABLE可用 UNAVAILABLE不可用。 */
    private String state;

    /** 不可用原因：MISSING、MOCK_PLACEHOLDER、UNSUPPORTED、PREVIEW_FAILED。 */
    private String unavailableReason;

    /** 系统签发的短期预览地址，仅可用项返回。 */
    private String previewUrl;

    private String capturedAt;
}
