export type RiskId = string | number;

export interface RiskAlertQuery extends PageQuery {
    alertNo?: string;
    customerId?: RiskId;
    loanContractId?: RiskId;
    alertLevel?: string;
    alertStatus?: string;
    strategyVersion?: string;
    params?: Record<string, unknown>;
}

export interface RiskAlertVO extends BaseEntity {
    alertId: RiskId;
    alertNo: string;
    sourceEventId?: string;
    customerId: RiskId;
    loanContractId?: RiskId;
    alertType?: string;
    alertLevel: string;
    alertStatus: string;
    strategyVersion?: string;
    behaviorScore?: number;
    evidenceData?: string;
    levelHistory?: string;
    statusHistory?: string;
    firstAlertTime?: string;
    lastAlertTime?: string;
    closedTime?: string;
}

export interface RiskAlertStatusForm {
    status: "ESCALATED" | "DOWNGRADED" | "CLOSED";
    reason: string;
}

export interface RiskActionVO extends BaseEntity {
    actionId: RiskId;
    actionRequestId: string;
    alertId: RiskId;
    actionType: string;
    actionStatus: string;
    creditStatus?: string;
    creditRejectReason?: string;
    lastError?: string;
    attemptNo?: number;
    retryCount?: number;
    nextRetryTime?: string;
    reconcileStatus?: string;
    effectStatus?: string;
    effectResult?: string;
}

/** 预警/处置管理端契约；实际 Controller 完成后需继续核对该命令对象。 */
export interface RiskActionForm {
    actionType: "OBSERVE" | "MANUAL_CHECK" | "REDUCE_LIMIT" | "FREEZE" | "UNFREEZE" | "COLLECTION";
    reason: string;
    requestPayload?: string;
    approvalId?: RiskId;
}
