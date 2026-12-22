package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 版本化授信草稿及正式提交快照。旧申请不写本表，不解释历史决定。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_apply_version")
public class CreditApplyVersion extends BaseEntity {
    @TableId(value = "version_id")
    private Long versionId;
    private Long applyId;
    private Integer versionNo;
    /** DRAFT/FROZEN/OFFERED/CONFIRMED/SIGNED/REJECTED/BLOCKED/SUPERSEDED。 */
    private String status;
    private String requestId;
    private String requestHash;
    private String payloadData;
    private String payloadHash;
    private String frozenRequestId;
    private String frozenRequestHash;
    private LocalDateTime frozenAt;
    private String riskRequestId;
    private Long riskDecisionId;
    private String riskProcessStatus;
    private String riskResult;
    private String riskFinalFlag;
    private String riskReasonSummary;
    private BigDecimal riskSuggestAmount;
    private Integer riskSuggestTerm;
    private BigDecimal riskSuggestRate;
}
