export interface CreditProductRiskConfigQuery {
    productId?: string | number;
}

export interface CreditProductRiskConfigVO extends BaseEntity {
    riskConfigId: string | number;
    productId: string | number;
    versionNo?: number;
    configStatus?: string;
    baseRate?: number;
    minInterestRate?: number;
    maxInterestRate?: number;
    riskPremiumCap?: number;
    riskGradeRatesJson?: string;
    catCalcVersion?: string;
    minAmount?: number;
    maxAmount?: number;
    trialMinAmount?: number;
    termOptionsJson?: string;
    minDownPaymentRate?: number;
    maxDtiRate?: number;
    autoEffectiveFlag?: string;
    changeSummary?: string;
    submittedBy?: string;
    submittedTime?: string;
    approvedBy?: string;
    approvedTime?: string;
    effectiveTime?: string;
    expireTime?: string;
    configHash?: string;
    remark?: string;
}

export interface CreditProductRiskConfigForm {
    riskConfigId?: string | number;
    productId?: string | number;
    baseRate?: number;
    minInterestRate?: number;
    maxInterestRate?: number;
    riskPremiumCap?: number;
    riskGradeRatesJson?: string;
    catCalcVersion?: string;
    minAmount?: number;
    maxAmount?: number;
    trialMinAmount?: number;
    termOptionsJson?: string;
    minDownPaymentRate?: number;
    maxDtiRate?: number;
    autoEffectiveFlag?: string;
    changeSummary?: string;
    effectiveTime?: string;
    expireTime?: string;
    remark?: string;
    operatorId?: string;
    approvalOpinion?: string;
}
