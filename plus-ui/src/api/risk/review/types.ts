import type { RiskDecisionDetailVO } from "@/api/risk/decision/types";

export type RiskId = string | number;

export interface RiskReviewQuery extends PageQuery {
    taskNo?: string;
    decisionId?: RiskId;
    bizType?: string;
    bizId?: RiskId;
    customerId?: RiskId;
    productId?: RiskId;
    taskStatus?: string;
    priority?: string;
    skillCode?: string;
    assigneeId?: RiskId;
    params?: Record<string, unknown>;
}

export interface RiskReviewTaskVO extends BaseEntity {
    reviewTaskId: RiskId;
    taskNo: string;
    decisionId: RiskId;
    bizType?: string;
    bizId?: RiskId;
    customerId?: RiskId;
    productId?: RiskId;
    applyAmount?: number;
    currency?: string;
    riskLevel?: string;
    machineResult?: string;
    machineReasonCodes?: string;
    finalResult?: string;
    reviewType?: string;
    taskStatus: string;
    priority?: string;
    skillCode?: string;
    assigneeId?: RiskId;
    assigneeName?: string;
    firstReviewerId?: RiskId;
    secondReviewerId?: RiskId;
    claimedTime?: string;
    dueTime?: string;
    finishTime?: string;
    hardLimitFlag?: string;
    overrideFlag?: string;
    reasonCode?: string;
    opinion?: string;
    version?: number;
}

export interface RiskReviewDetailVO {
    task: RiskReviewTaskVO;
    evidence: RiskDecisionDetailVO;
    sensitiveMasked: boolean;
}

export interface RiskReviewAssignForm {
    assigneeId: RiskId;
    assigneeName: string;
}

/** 页面编辑状态；提交前转换为复审或补件后端契约。 */
export interface RiskReviewDecisionForm {
    result: "PASS" | "REJECT" | "SUPPLEMENT";
    reasonCode: string;
    opinion: string;
    overrideMachine: boolean;
    supplementItems?: string;
    supplementDeadline?: string;
}

export interface RiskReviewCompleteForm {
    finalResult: "PASS" | "REJECT";
    reasonCode: string;
    opinion: string;
}

export interface RiskReviewSecondForm {
    approved: boolean;
    reasonCode: string;
    opinion: string;
}

export interface RiskReviewSupplementForm {
    items: string[];
    supplementUri?: string;
    deadline?: string;
    opinion: string;
}
