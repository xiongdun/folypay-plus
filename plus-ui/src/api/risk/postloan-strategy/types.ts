export type RiskId = string | number;

export interface PostloanPolicyActionRule {
  type: string;
  minLevel: string;
  maxLevel: string;
  eventType?: string;
}

export interface PostloanPolicyDefinition {
  schemaVersion: number;
  mediumThreshold: number;
  highThreshold: number;
  criticalThreshold: number;
  overdueRiskDelta: number;
  lostContactRisk: number;
  missingBehaviorScorePath: 'OBSERVE' | 'MANUAL_CHECK' | 'SKIP';
  reason: string;
  actions: PostloanPolicyActionRule[];
}

export interface PostloanStrategyLifecycle {
  lifecycleId: RiskId;
  action: string;
  actor?: string;
  reason?: string;
  beforeStatus?: string;
  afterStatus?: string;
  occurredTime?: string;
}

export interface PostloanStrategyVersionVO {
  versionId: RiskId;
  strategyId: RiskId;
  strategyCode: string;
  strategyName?: string;
  versionNo: string;
  releaseMode: string;
  grayPercentage?: number;
  productCode?: string;
  overdueStage?: string;
  customerGroup?: string;
  minBehaviorScore?: number;
  maxBehaviorScore?: number;
  definitionJson?: string;
  versionStatus: string;
  artifactHash?: string;
  submittedBy?: string;
  approvedBy?: string;
  approvedTime?: string;
  approvalOpinion?: string;
  effectiveTime?: string;
  expireTime?: string;
  previousVersionId?: RiskId;
  priority?: number;
  remark?: string;
  currentChampion?: boolean;
  dependentChampionVersionId?: RiskId;
  structuredDefinition?: boolean;
  decodedDefinition?: PostloanPolicyDefinition;
  lifecycle?: PostloanStrategyLifecycle[];
  championChangeSummary?: { championVersionNo?: string; changedFields?: string[] };
}

export interface PostloanStrategyQuery {
  pageNum?: number;
  pageSize?: number;
  strategyCode?: string;
  status?: string;
  mode?: string;
  productCode?: string;
  overdueStage?: string;
}

export interface PostloanStrategyCreateForm {
  strategyCode: string;
  strategyName?: string;
  versionNo: string;
  releaseMode: 'CHAMPION' | 'SHADOW' | 'GRAY';
  grayPercentage?: number;
  productCode: string;
  overdueStage: string;
  customerGroup: string;
  minBehaviorScore?: number;
  maxBehaviorScore?: number;
  definition: PostloanPolicyDefinition;
  effectiveTime?: string;
  expireTime?: string;
  priority: number;
  remark?: string;
}

export interface PostloanStrategyActionForm {
  reason: string;
  expectedChampionVersionId?: RiskId;
}

export interface PostloanStrategyPreviewForm extends Omit<PostloanStrategyCreateForm, 'strategyCode' | 'strategyName' | 'versionNo' | 'remark'> {
  versionId?: RiskId;
  versionNo?: string;
  eventType: string;
  overdueDays: number;
  eventProductCode: string;
  eventCustomerGroup: string;
  behaviorScore?: number;
  lostContact: boolean;
  occurredTime?: string;
}

export interface PostloanPreviewSide {
  versionId?: RiskId;
  versionNo?: string;
  releaseMode?: string;
  level?: string;
  riskScore?: number;
  actions: string[];
  missingBehaviorScore: boolean;
  missingPath?: string;
  reason?: string;
}

export interface PostloanPreviewResult {
  champion?: PostloanPreviewSide;
  candidate?: PostloanPreviewSide;
  changed: boolean;
  behaviorScoreMissing: boolean;
}

export interface PostloanObservationResult {
  summary: Record<string, unknown>;
  samples: Array<{
    diffId: RiskId;
    eventId?: string;
    customerId?: RiskId;
    loanContractId?: RiskId;
    candidateMode?: string;
    appliedFlag?: string;
    occurredTime?: string;
    diff: Record<string, unknown>;
  }>;
}
