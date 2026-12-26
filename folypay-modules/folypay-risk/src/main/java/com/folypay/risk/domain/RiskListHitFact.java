package com.folypay.risk.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 名单原始命中事实 risk_list_hit_fact(不可变追加)。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("risk_list_hit_fact")
public class RiskListHitFact extends BaseEntity {

    @TableId(value = "hit_fact_id")
    private Long hitFactId;

    private String subjectType;

    private String subjectHash;

    private Long subjectId;

    private Long institutionId;

    private String institutionCode;

    private Long productId;

    private String productCode;

    /** 命中类型(QUERY APPLICATION DISBURSEMENT OVERDUE CURRENT_OVERDUE) */
    private String hitType;

    /** 命中状态(ACTIVE RESOLVED NORMAL_SETTLED EXPIRED) */
    private String hitStatus;

    private String severity;

    private LocalDateTime hitTime;

    private LocalDateTime availableTime;

    private String sourceType;

    private String sourceRef;

    private String rawIdentifierHash;

    private BigDecimal amount;

    private String currency;

    private Integer overdueDays;

    private String idempotencyKey;

    private String remark;

    @TableLogic
    private String delFlag;
}
