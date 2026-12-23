import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';
import type { CreditAuditBusinessType, CreditAuditRiskEvidenceVO, CreditAuditTimelineVO } from './types';

const base = '/credit/admin/audit';

export const getCreditAuditTimeline = (
  businessType: CreditAuditBusinessType,
  businessId: string | number
): AxiosPromise<CreditAuditTimelineVO> =>
  request({ url: `${base}/timeline/${businessType}/${businessId}`, method: 'get' });

export const getCreditRiskEvidence = (
  businessType: CreditAuditBusinessType,
  businessId: string | number
): AxiosPromise<CreditAuditRiskEvidenceVO> =>
  request({ url: `${base}/risk-evidence/${businessType}/${businessId}`, method: 'get' });

export const getCreditRiskAction = (actionRequestId: string): AxiosPromise<Record<string, any>> =>
  request({ url: `${base}/risk-action/${actionRequestId}`, method: 'get' });
