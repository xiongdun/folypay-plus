export interface CreditRiskStepUpVO extends BaseEntity {
    stepUpId: string | number;
    stepUpNo?: string;
    requestId?: string;
    decisionId?: string | number;
    applyId?: string | number;
    customerId?: string | number;
    riskDispositionCode?: string;
    verificationType?: string;
    verificationOrderId?: string | number;
    attemptLimit?: number;
    attemptCount?: number;
    stepUpStatus?: string;
    requiredFlag?: string;
    earliestDisburseTime?: string;
    expireTime?: string;
    completedTime?: string;
    resultJson?: string;
    remark?: string;
}

export interface CreditIdentityVerificationVO {
    verificationId?: string | number;
    verificationRequestId?: string;
    applyId?: string | number;
    creditApplyNo?: string;
    mallOrderNo?: string;
    customerId?: string | number;
    verificationType?: string;
    decisionId?: string | number;
    stepUpId?: string | number;
    attemptLimit?: number;
    attemptNo?: number;
    status?: string;
}

export interface CreditVerificationApplyVO {
    stepUps: CreditRiskStepUpVO[];
    verifications: CreditIdentityVerificationVO[];
}

export interface CreditVerificationReviewForm {
    approved: boolean;
    reviewer?: string;
    reason?: string;
}
