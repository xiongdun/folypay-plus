package com.folypay.credit.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 额度调整风险决策回执。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@Data
public class CreditLimitAdjustVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 额度调整请求号。 */
    private String actionRequestId;
    /** 动作类型固定为 LIMIT_ADJUST。 */
    private String actionType;
    /** 处理状态：PROCESSING/SUCCESS/REJECTED/FAILED。 */
    private String status;
    /** 是否为重复请求的首次结果回放。 */
    private Boolean idempotentReplay;
    /** 失败或待处理时可使用原请求号重试。 */
    private Boolean retryable;
    /** 拒绝、失败或等待处理原因。 */
    private String reason;
    /** 完成时间。 */
    private LocalDateTime finishedTime;
    /** 关联风险决策ID。 */
    private Long decisionId;
    /** 风险业务结果。 */
    private String riskResult;
    /** 风险等级。 */
    private String riskGrade;
    /** 主处置码。 */
    private String dispositionCode;
    /** 额度账户ID。 */
    private Long lineId;
    /** 授信合同ID。 */
    private Long creditContractId;
    /** 客户ID。 */
    private Long customerId;
    /** 授信合同编号。 */
    private String contractNo;
    /** 调用方请求的目标额度。 */
    private BigDecimal requestedAmount;
    /** 风险建议或采用的目标额度。 */
    private BigDecimal riskSuggestedAmount;
    /** 调整前总额度。 */
    private BigDecimal previousAmount;
    /** 调整后总额度。 */
    private BigDecimal adjustedAmount;
    /** 当前已用额度。 */
    private BigDecimal usedAmount;
    /** 当前可用额度。 */
    private BigDecimal availableAmount;
    /** 当前冻结额度。 */
    private BigDecimal frozenAmount;
    /** 当前额度状态。 */
    private String lineStatus;
    /** 额度变动类型：INCREASE/DECREASE/NONE。 */
    private String lineChangeType;
}
