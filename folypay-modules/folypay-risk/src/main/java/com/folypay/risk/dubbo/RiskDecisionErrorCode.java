package com.folypay.risk.dubbo;

import lombok.Getter;

/** 决策 Dubbo 与管理端文档共用的业务错误码及建议 HTTP 映射。 */
@Getter
public enum RiskDecisionErrorCode {

    INVALID_DECISION_REQUEST(400, "请求字段、业务键或重评关联不合法"),
    DECISION_REQUEST_CONFLICT(409, "相同业务键对应不同报文或状态冲突"),
    DECISION_NOT_FOUND(404, "按场景和请求流水号未找到决策"),
    DECISION_TIMEOUT(504, "决策超过技术时间预算，可按原业务键恢复"),
    DECISION_EXECUTION_ERROR(500, "决策技术执行失败，不伪造业务拒绝"),
    DECISION_EVIDENCE_ERROR(500, "证据保存失败，不返回最终业务结论"),
    RISK_EVENT_REJECTED(400, "事件字段或关联数据校验失败");

    private final int httpStatus;
    private final String description;

    RiskDecisionErrorCode(int httpStatus, String description) {
        this.httpStatus = httpStatus;
        this.description = description;
    }
}
