package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 风险决策请求
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Data
public class RemoteRiskDecisionBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 请求流水号，与同一场景编码共同构成业务幂等键
     */
    private String requestId;

    /**
     * 决策场景编码
     */
    private String sceneCode;

    /**
     * 业务类型
     */
    private String bizType;

    /**
     * 业务标识
     */
    private Long bizId;

    /**
     * 业务单号
     */
    private String bizNo;

    /**
     * 渠道编码
     */
    private String channelCode;

    /**
     * 合作方编码
     */
    private String partnerCode;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 产品ID
     */
    private Long productId;

    /**
     * 业务发生时间，即本次决策时点
     */
    private LocalDateTime occurredAt;

    /**
     * 重新评估时关联的原决策ID（可选）
     */
    private Long originalDecisionId;

    /**
     * 决策域（可选，CREDIT 信用风险 FRAUD 反欺诈），缺省按场景默认域执行
     */
    private String decisionDomain;

    /**
     * 决策时点上下文快照
     */
    private Map<String, Object> contextSnapshot = new LinkedHashMap<>();

    /**
     * 扩展字段
     */
    private Map<String, Object> extensions = new LinkedHashMap<>();

}
