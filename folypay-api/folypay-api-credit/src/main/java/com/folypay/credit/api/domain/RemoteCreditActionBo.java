package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** risk 发往 credit 的幂等贷后处置命令。 */
@Data
public class RemoteCreditActionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    /** 全局处置请求号，查询和重试保持不变 */
    private String actionRequestId;
    /** 处置类型，支持 FREEZE/UNFREEZE/REDUCE_LIMIT/COLLECTION/STEP_UP/OBSERVE/MANUAL_CHECK/DELAY */
    private String actionType;
    private Long alertId;
    /** 触发本动作的风险决策ID */
    private Long decisionId;
    private Long customerId;
    private Long creditContractId;
    private Long loanContractId;
    private Long lineId;
    private Long scheduleId;
    /** REDUCE_LIMIT 时为目标总额度，不是变动差额 */
    private BigDecimal amount;
    private String currency;
    private String reason;
    private String collectionType;
    private String collectionContent;
    /** 风险要求加验的验证类型，如 OTP/OCR/LIVENESS/FACE_MATCH */
    private java.util.List<String> verificationTypes = new java.util.ArrayList<>();
    /** 加验允许尝试次数 */
    private Integer attemptLimit;
    /** 加验或延迟动作的生效/截止时间 */
    private LocalDateTime expiresAt;
    /** 延迟放款的最早允许时间 */
    private LocalDateTime earliestDisburseTime;
    /** 风险建议或批准的期限、利率、首付等目标值 */
    private Integer targetTerm;
    private BigDecimal targetRate;
    private BigDecimal targetDownPayment;
    /** 催收结构化结果、承诺还款与下次跟进 */
    private String structuredResult;
    private LocalDateTime promiseDate;
    private BigDecimal promiseAmount;
    private LocalDateTime nextFollowTime;
    private String contactChannel;
    /** 扩展结构化载荷，避免敏感明文 */
    private Map<String, Object> structuredPayload = new LinkedHashMap<>();
    private Map<String, Object> extensions = new LinkedHashMap<>();
}
