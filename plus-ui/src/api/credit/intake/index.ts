import type { AxiosPromise } from '@/utils/api-types';
import type { PageResult } from '@/api/types';
import request from '@/utils/request';
import type { CreditApplyVO } from '../common/types';
import type {
  CreditIntakeDetailVO,
  CreditIntakeQuery,
  CreditIntakeRawPayloadVO,
  CreditIntakeRecoverCommand,
  CreditIntakeRecoverReceipt
} from './types';

const base = '/credit/admin/intake';

export const listCreditIntake = (query?: CreditIntakeQuery): AxiosPromise<PageResult<CreditApplyVO>> =>
  request({ url: `${base}/list`, method: 'get', params: query });

export const getCreditIntake = (applyId: string | number): AxiosPromise<CreditIntakeDetailVO> =>
  request({ url: `${base}/${applyId}`, method: 'get' });

export const getCreditIntakeRaw = (applyId: string | number): AxiosPromise<CreditIntakeRawPayloadVO> =>
  request({ url: `${base}/${applyId}/raw`, method: 'get' });

export const recoverCreditIntake = (
  applyId: string | number,
  data: CreditIntakeRecoverCommand
): AxiosPromise<CreditIntakeRecoverReceipt> =>
  request({ url: `${base}/${applyId}/recover`, method: 'post', data });
