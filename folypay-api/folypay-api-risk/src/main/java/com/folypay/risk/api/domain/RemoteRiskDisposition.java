package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 分层风险处置建议，由 credit 在产品和政策约束内决定最终执行值。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
public class RemoteRiskDisposition implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 处置编码，如 PASS/REJECT/MANUAL/SUPPLEMENT/STEP_UP/MANUAL_REVIEW/REDUCE_LIMIT/
     * APPROVE_LOW_AMOUNT/SHORTEN_TERM/DELAY/GANG_DOWNGRADE/DUNNING/FREEZE/OBSERVE
     */
    private String code;

    /**
     * 处置对象，如 APPLICANT/LOAN/LINE/COLLECTION
     */
    private String target;

    /**
     * 执行优先级，数值越小越先执行
     */
    private Integer priority;

    /**
     * 触发该处置的原因码
     */
    private String reasonCode;

    /**
     * 所需身份验证类型，如 OTP/OCR/LIVENESS/FACE_MATCH/MANUAL
     */
    private List<String> requiredVerifications = new ArrayList<>();

    /**
     * 处置参数，例如降额目标、缩期目标、延迟天数、最早放款时间、催收方式等
     */
    private Map<String, Object> parameters = new LinkedHashMap<>();

    /**
     * 内部说明，不得直接展示给客户
     */
    private String description;
}
