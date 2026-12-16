package com.folypay.risk.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 风险业务事件
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Data
public class RemoteRiskEventBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 全局事件编号，接收方按此编号去重
     */
    private String eventId;

    /**
     * 事件类型
     */
    private String eventType;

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
     * 授信合同ID
     */
    private Long creditContractId;

    /**
     * 用信合同(借据)ID
     */
    private Long loanContractId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 产品ID
     */
    private Long productId;

    /**
     * 事件发生时间
     */
    private LocalDateTime occurredAt;

    /**
     * 事件模式版本，旧事件缺省时兼容为1.0
     */
    private String schemaVersion = "1.0";

    /**
     * 链路追踪ID
     */
    private String traceId;

    /**
     * 事件发生时点的上下文快照
     */
    private Map<String, Object> contextSnapshot = new LinkedHashMap<>();

    /**
     * 扩展字段
     */
    private Map<String, Object> extensions = new LinkedHashMap<>();

}
