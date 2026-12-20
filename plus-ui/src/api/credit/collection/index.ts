import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import request from '@/utils/request';
import type { CreditCommandReceiptVO } from '../common/types';
import type {
  CreditCollectionAssignCommand,
  CreditCollectionAttachmentVO,
  CreditCollectionClaimCommand,
  CreditCollectionDetailVO,
  CreditCollectionFollowupCommand,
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
