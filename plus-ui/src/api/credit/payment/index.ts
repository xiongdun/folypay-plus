import type { PageResult } from '@/api/types';
import type { AxiosPromise } from '@/utils/api-types';
import request from '@/utils/request';
import type {
  CreditPaymentAttemptVO,
  CreditPaymentEventVO,
  CreditPaymentId,
  CreditPaymentMonitoring,
  CreditPaymentOrderQuery,
  CreditPaymentOrderVO,
  CreditPaymentReconActionVO,
  CreditPaymentReconBatchQuery,
  CreditPaymentReconBatchVO,
  CreditPaymentReconDiffVO,
  PaymentManualReviewCommand,
  PaymentReconRecoveryRequestCommand,
  PaymentReconRecoveryReviewCommand,
  PaymentReconResolveCommand,
  PaymentReconRunCommand
} from './types';
import type { CreditCommandReceiptVO } from '../common/types';

const orderBase = '/credit/payment/order';
const reconBase = '/credit/payment/recon';

export const listPaymentOrder = (query?: CreditPaymentOrderQuery): AxiosPromise<PageResult<CreditPaymentOrderVO>> => {
  return request({ url: `${orderBase}/list`, method: 'get', params: query });
};

export const getPaymentOrder = (paymentOrderId: CreditPaymentId): AxiosPromise<CreditPaymentOrderVO> => {
  return request({ url: `${orderBase}/${paymentOrderId}`, method: 'get' });
};

export const listPaymentOrderAttempts = (paymentOrderId: CreditPaymentId): AxiosPromise<CreditPaymentAttemptVO[]> => {
  return request({ url: `${orderBase}/${paymentOrderId}/attempts`, method: 'get' });
};

export const listPaymentOrderEvents = (paymentOrderId: CreditPaymentId): AxiosPromise<CreditPaymentEventVO[]> => {
  return request({ url: `${orderBase}/${paymentOrderId}/events`, method: 'get' });
};

/** 只按原交易查单恢复，不重发资金请求，也不存在“强制成功”接口。 */
export const recoverPaymentOrder = (paymentOrderId: CreditPaymentId): AxiosPromise<CreditPaymentOrderVO> => {
  return request({ url: `${orderBase}/${paymentOrderId}/recover`, method: 'post', data: {} });
};

export const refreshPaymentOrderInstruction = (paymentOrderId: CreditPaymentId): AxiosPromise<CreditPaymentOrderVO> => {
  return request({ url: `${orderBase}/${paymentOrderId}/instruction`, method: 'post', data: {} });
};

export const retryPaymentOrderPosting = (paymentOrderId: CreditPaymentId): AxiosPromise<CreditPaymentOrderVO> => {
  return request({ url: `${orderBase}/${paymentOrderId}/retry-posting`, method: 'post', data: {} });
};

/** 仅记录人工核对结论并解除 H5 提前还款阻塞，不修改渠道状态或本地入账/核销结果。 */
export const manualReviewPaymentOrder = (
  paymentOrderId: CreditPaymentId,
  data: PaymentManualReviewCommand
): AxiosPromise<CreditCommandReceiptVO> => {
  return request({ url: `${orderBase}/${paymentOrderId}/manual-review`, method: 'post', data });
};

export const getPaymentOrderMonitoring = (): AxiosPromise<CreditPaymentMonitoring> => {
  return request({ url: `${orderBase}/monitoring`, method: 'get' });
};

export const listPaymentManualQueue = (): AxiosPromise<CreditPaymentOrderVO[]> => {
  return request({ url: `${orderBase}/manual-queue`, method: 'get' });
};

export const runPaymentRecon = (data: PaymentReconRunCommand): AxiosPromise<CreditPaymentReconBatchVO> => {
  return request({ url: `${reconBase}/run`, method: 'post', data });
};

export const listPaymentReconBatches = (query?: CreditPaymentReconBatchQuery): AxiosPromise<PageResult<CreditPaymentReconBatchVO>> => {
  return request({ url: `${reconBase}/batches`, method: 'get', params: query });
};

export const listPaymentReconBatchDiffs = (batchId: CreditPaymentId, status?: string): AxiosPromise<CreditPaymentReconDiffVO[]> => {
  return request({ url: `${reconBase}/batches/${batchId}/diffs`, method: 'get', params: status ? { status } : undefined });
};

export const listPaymentReconDiffs = (status?: string): AxiosPromise<CreditPaymentReconDiffVO[]> => {
  return request({ url: `${reconBase}/diffs`, method: 'get', params: status ? { status } : undefined });
};

export const listPaymentReconActions = (diffId: CreditPaymentId): AxiosPromise<CreditPaymentReconActionVO[]> => {
  return request({ url: `${reconBase}/diffs/${diffId}/actions`, method: 'get' });
};

export const requestPaymentDiffRecovery = (
  diffId: CreditPaymentId,
  data: PaymentReconRecoveryRequestCommand
): AxiosPromise<CreditPaymentReconDiffVO> => {
  return request({ url: `${reconBase}/diffs/${diffId}/recovery/request`, method: 'post', data });
};

export const reviewPaymentDiffRecovery = (
  diffId: CreditPaymentId,
  data: PaymentReconRecoveryReviewCommand
): AxiosPromise<CreditPaymentReconDiffVO> => {
  return request({ url: `${reconBase}/diffs/${diffId}/recovery/review`, method: 'post', data });
};

export const resolvePaymentDiff = (diffId: CreditPaymentId, data: PaymentReconResolveCommand): AxiosPromise<CreditPaymentReconDiffVO> => {
  return request({ url: `${reconBase}/diffs/${diffId}/resolve`, method: 'post', data });
};
