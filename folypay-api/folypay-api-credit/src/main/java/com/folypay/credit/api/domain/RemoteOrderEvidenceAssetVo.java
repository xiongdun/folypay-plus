package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 订单关联的信贷侧影像证据摘要，只读返回编码、受控引用与可用状态。
 * 模拟供应商占位引用不标记为可用。
 */
@Data
public class RemoteOrderEvidenceAssetVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** IDENTITY_DOCUMENT证据照 LIVENESS活体与人脸 SIGNATURE合同签署。 */
    private String category;

    /** INE_FRONT、INE_BACK、LIVENESS、FACE_MATCH、SIGNATURE。 */
    private String code;

    /** 仅可用项返回真实加密存储引用。 */
    private String resourceRef;

    /** AVAILABLE可用 UNAVAILABLE不可用。 */
    private String state;

    /** 不可用原因：MISSING、MOCK_PLACEHOLDER、UNSUPPORTED。 */
    private String unavailableReason;

    private LocalDateTime capturedAt;
}
