package com.folypay.risk.dubbo;

/** 离线维护的 Dubbo 与管理端 OpenAPI 示例，契约测试直接核对真实 DTO。 */
public final class RiskDecisionOpenApiContract {

    public static final String ERROR_CODES = "错误码：INVALID_DECISION_REQUEST(400)、DECISION_REQUEST_CONFLICT(409)、"
        + "DECISION_NOT_FOUND(404)、DECISION_TIMEOUT(504)、DECISION_EXECUTION_ERROR(500)、"
        + "DECISION_EVIDENCE_ERROR(500)、RISK_EVENT_REJECTED(400)。Dubbo 异常不得映射为默认 PASS。";

    public static final String EVALUATE_REQUEST_EXAMPLE = """
        {
          "requestId": "REQ-20261216-0001",
          "sceneCode": "CREDIT",
          "bizType": "CREDIT",
          "bizId": 1001,
          "bizNo": "CA-1001",
          "channelCode": "APP",
          "partnerCode": "PARTNER-MX",
          "customerId": 2001,
          "productId": 3001,
          "occurredAt": "2026-12-16T10:20:30",
          "contextSnapshot": {
            "baseScore": 800,
            "fraudScore": 100,
            "applyAmount": 12000.00,
            "riskAmountLimit": 10000.00,
            "baseRate": 0.12,
            "riskPremium": 0.015,
            "customerGroup": "STANDARD"
          },
          "extensions": {"traceId": "trace-risk-0001"}
        }
        """;

    public static final String EVALUATE_RESPONSE_EXAMPLE = """
        {
          "decisionId": 5001,
          "requestId": "REQ-20261216-0001",
          "processStatus": "SUCCESS",
          "riskResult": "PASS",
          "finalFlag": true,
          "riskScore": 685.50,
          "fraudScore": 12.34,
          "riskGrade": "LOW",
          "suggestAmount": 50000.00,
          "suggestRate": 0.1234,
          "reasonCodes": ["PASS_POLICY"],
          "versions": {
            "strategyVersion": "STRATEGY-V1",
            "releaseId": 4001,
            "variableSetVersion": "VARIABLES-V1",
            "offlineDataVersion": "OFFLINE-20261216",
            "engineVersion": "ENGINE-1.0.0",
            "ruleArtifactVersion": "RULE-SHA256-V1",
            "modelVersions": {"APPLICATION_SCORE": "MODEL-V1"}
          },
          "degradeCode": "",
          "totalCostMs": 128,
          "extensions": {"attemptNo": 1}
        }
        """;

    public static final String EVENT_BATCH_EXAMPLE = """
        [{
          "eventId": "EVENT-20261216-0001",
          "eventType": "OVERDUE",
          "sceneCode": "POSTLOAN",
          "bizType": "LOAN",
          "bizId": 7001,
          "bizNo": "LN-7001",
          "creditContractId": 6001,
          "loanContractId": 7001,
          "customerId": 2001,
          "productId": 3001,
          "occurredAt": "2026-12-16T11:00:00",
          "schemaVersion": "1.0",
          "traceId": "trace-risk-0001",
          "contextSnapshot": {"overdueDays": 3, "currency": "MXN"},
          "extensions": {}
        }]
        """;

    public static final String DUBBO_EVALUATE_CALL = "remoteRiskService.evaluate(request)；"
        + "超时后使用 remoteRiskService.getDecision(\"CREDIT\", \"REQ-20261216-0001\") 恢复，不更换 requestId。";
    public static final String MANAGEMENT_LIST_CALL = "GET /risk/decision/list?sceneCode=CREDIT&requestId=REQ-20261216-0001&pageNum=1&pageSize=10";
    public static final String MANAGEMENT_DETAIL_CALL = "GET /risk/decision/5001（需要 risk:decision:query，响应加密）";

    private RiskDecisionOpenApiContract() {
    }
}
