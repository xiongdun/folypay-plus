import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import request from '@/utils/request';
import type { CreditCommandReceiptVO } from '../common/types';
import type {
  CreditCollectionAssignCommand,
  CreditCollectionAttachmentVO,
  CreditCollectionClaimCommand,
  CreditCollectionAssignStrategyForm,
  CreditCollectionAssignStrategyVO,
  CreditCollectionAssignmentVO,
  CreditCollectionDetailVO,
  CreditCollectionFollowupCommand,
  CreditCollectionPromiseForm,
  CreditCollectionPromiseVO,
  CollectionPerformanceDetailVO,
  CollectionPerformanceQuery,
  CollectionPerformanceVO,
  StructuredCollectionRecordForm,
  CreditCollectionQueueItemVO,
  CreditCollectionQueueQuery
} from './types';

const base = '/credit/admin/collection';

export const listCreditCollectionQueue = (query?: CreditCollectionQueueQuery): AxiosPromise<PageResult<CreditCollectionQueueItemVO>> =>
  request({ url: `${base}/queue`, method: 'get', params: query });

export const listCreditCollection = (query?: CreditCollectionQueueQuery): AxiosPromise<PageResult<CreditCollectionQueueItemVO>> =>
  request({ url: `${base}/list`, method: 'get', params: query });

export const getCreditCollection = (loanContractId: string | number): AxiosPromise<CreditCollectionDetailVO> =>
  request({ url: `${base}/${loanContractId}`, method: 'get' });

export const claimCreditCollection = (loanContractId: string | number, data: CreditCollectionClaimCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${loanContractId}/claim`, method: 'post', data });

export const assignCreditCollection = (loanContractId: string | number, data: CreditCollectionAssignCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${loanContractId}/assign`, method: 'post', data });

export const followupCreditCollection = (loanContractId: string | number, data: CreditCollectionFollowupCommand): AxiosPromise<CreditCommandReceiptVO> =>
  request({ url: `${base}/${loanContractId}/followup`, method: 'post', data });

export const getCreditCollectionAttachment = (loanContractId: string | number, recordId: string | number): AxiosPromise<CreditCollectionAttachmentVO> =>
  request({ url: `${base}/${loanContractId}/attachments/${recordId}`, method: 'get' });


export const listCreditCollectionStrategies = (): AxiosPromise<CreditCollectionAssignStrategyVO[]> =>
  request({ url: `${base}/strategy/list`, method: 'get' });

export const saveCreditCollectionStrategy = (data: CreditCollectionAssignStrategyForm): AxiosPromise<CreditCollectionAssignStrategyVO> =>
  request({ url: `${base}/strategy`, method: 'post', data });

export const activateCreditCollectionStrategy = (strategyId: string | number): AxiosPromise<CreditCollectionAssignStrategyVO> =>
  request({ url: `${base}/strategy/${strategyId}/activate`, method: 'post' });

export const listCreditCollectionAssignments = (caseId: string | number): AxiosPromise<CreditCollectionAssignmentVO[]> =>
  request({ url: `${base}/ops/case/${caseId}/assignments`, method: 'get' });

export const reassignCreditCollectionCase = (caseId: string | number, preferredOwnerId: string): AxiosPromise<Record<string, unknown>> =>
  request({ url: `${base}/ops/case/${caseId}/reassign`, method: 'post', data: { preferredOwnerId } });

export const listCreditCollectionPromises = (caseId: string | number): AxiosPromise<CreditCollectionPromiseVO[]> =>
  request({ url: `${base}/ops/promises`, method: 'get', params: { caseId } });

export const createCreditCollectionPromise = (data: CreditCollectionPromiseForm): AxiosPromise<CreditCollectionPromiseVO> =>
  request({ url: `${base}/ops/promises`, method: 'post', data });

export const markCreditCollectionPromiseKept = (promiseId: string | number, data: CreditCollectionPromiseForm): AxiosPromise<CreditCollectionPromiseVO> =>
  request({ url: `${base}/ops/promises/${promiseId}/kept`, method: 'post', data });

export const cancelCreditCollectionPromise = (promiseId: string | number, data: CreditCollectionPromiseForm): AxiosPromise<CreditCollectionPromiseVO> =>
  request({ url: `${base}/ops/promises/${promiseId}/cancel`, method: 'post', data });

export const submitStructuredCollectionRecord = (data: StructuredCollectionRecordForm): AxiosPromise<Record<string, unknown>> =>
  request({ url: `${base}/ops/structured-record`, method: 'post', data });

export const listCollectionPerformance = (params?: CollectionPerformanceQuery): AxiosPromise<CollectionPerformanceVO[]> =>
  request({ url: `${base}/ops/performance`, method: 'get', params });

export const drillDownCollectionPerformance = (params: CollectionPerformanceQuery & { groupKey: string }): AxiosPromise<CollectionPerformanceDetailVO[]> =>
  request({ url: `${base}/ops/performance/drilldown`, method: 'get', params });
