import type { CreditRemoteSummaryVO } from '../common/types';

export interface CreditAuditEventVO {
  eventId: string;
  source: string;
  eventType?: string;
  title?: string;
  occurredTime?: string;
  recordedTime?: string;
  actor?: string;
  requestNo?: string;
  referenceNo?: string;
  fromStatus?: string;
  toStatus?: string;
  fromProcessStatus?: string;
  toProcessStatus?: string;
  amount?: number;
  currency?: string;
  riskDecisionId?: string | number;
  detail?: string;
  attributes?: Record<string, any>;
}

export interface CreditAuditTimelineVO {
  businessType: string;
  businessId: string | number;
  businessNo?: string;
  customerId?: string | number;
  contractNo?: string;
  billNo?: string;
  mallOrderNo?: string;
  generatedTime?: string;
  sourceCounts: Record<string, number>;
  events: CreditAuditEventVO[];
}

export interface CreditAuditRiskEvidenceVO {
  businessType: string;
  businessId: string | number;
  businessNo?: string;
  riskDecisionId?: string | number;
  riskRequestId?: string;
  riskDetailRoute?: string;
  summary?: CreditRemoteSummaryVO;
}

export type CreditAuditBusinessType = 'CREDIT' | 'LOAN';
