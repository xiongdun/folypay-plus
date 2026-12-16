package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 复审任务与机器证据聚合详情。
 */
@Data
public class RiskReviewDetailVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 复审任务及处理状态 */
    private RiskReviewTaskVo task;
    /** 机器结论、变量、模型、版本、降级和时间线证据 */
    private RiskDecisionDetailVo evidence;
    /** 是否已按权限隐藏敏感字段 */
    private boolean sensitiveMasked;
}
