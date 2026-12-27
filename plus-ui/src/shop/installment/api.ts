import type { PageResult } from '@/api/types';
import { shopRequest } from '@/shop/utils/shopRequest';
import type {
  ConfirmPlanCommand,
  InstallmentActionReceipt,
  InstallmentBehaviorReport,
  InstallmentContractContent,
  InstallmentDeviceInfo,
  InstallmentDraft,
  InstallmentFileReceipt,
  InstallmentJourney,
  InstallmentListItem,
  InstallmentPayment,
  InstallmentPaymentType,
  InstallmentRepayPlan,
  InstallmentRequest,
  InstallmentSubmissionReceipt,
  InstallmentVerification,
  ReviseContractCommand,
  RevokeConsentCommand,
  SaveDraftCommand,
  SignContractCommand,
  StartDownPaymentCommand,
  StartRepaymentCommand,
  SubmitApplicationCommand,
  SubmitSupplementCommand,
  VerificationCommand
} from './types';

const base = '/mall/app/installment';

export function getMyInstallments(pageNum = 1, pageSize = 20): InstallmentRequest<PageResult<InstallmentListItem>> {
  return shopRequest<PageResult<InstallmentListItem>>({ url: `${base}/list`, method: 'get', params: { pageNum, pageSize } });
}

/** 与 AppInstallmentJourneyController 的实际路由保持一致。 */
export function getInstallmentJourney(orderNo: string): InstallmentRequest<InstallmentJourney> {
  return shopRequest<InstallmentJourney>({ url: `${base}/${encodeURIComponent(orderNo)}/journey`, method: 'get' });
}

export function getInstallmentDrafts(orderNo: string): InstallmentRequest<InstallmentDraft[]> {
  return shopRequest<InstallmentDraft[]>({ url: `${base}/${encodeURIComponent(orderNo)}/drafts`, method: 'get' });
}

export function saveInstallmentDraft(orderNo: string, section: string, data: SaveDraftCommand): InstallmentRequest<InstallmentDraft> {
  return shopRequest<InstallmentDraft>({
    url: `${base}/${encodeURIComponent(orderNo)}/drafts/${encodeURIComponent(section)}`,
    method: 'put',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function submitInstallmentApplication(orderNo: string, data: SubmitApplicationCommand): InstallmentRequest<InstallmentSubmissionReceipt> {
  return shopRequest<InstallmentSubmissionReceipt>({
    url: `${base}/${encodeURIComponent(orderNo)}/submit`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function reportInstallmentDevice(orderNo: string, data: { device: InstallmentDeviceInfo }): InstallmentRequest<{ accepted: boolean; applyNo?: string; missingReason?: string }> {
  return shopRequest({ url: `${base}/${encodeURIComponent(orderNo)}/device`, method: 'post', data, headers: { repeatSubmit: false }, timeout: 3000 });
}

export function reportInstallmentBehaviorEvents(orderNo: string, data: InstallmentBehaviorReport): InstallmentRequest<{ batchNo?: string; accepted: boolean; receivedCount: number; insertedCount: number; duplicateCount: number }> {
  return shopRequest({ url: `${base}/${encodeURIComponent(orderNo)}/behavior/events`, method: 'post', data, headers: { repeatSubmit: false }, timeout: 3000 });
}

export function startInstallmentIdentity(orderNo: string, data: VerificationCommand): InstallmentRequest<InstallmentVerification> {
  return shopRequest<InstallmentVerification>({
    url: `${base}/${encodeURIComponent(orderNo)}/identity/start`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function uploadInstallmentFile(
  file: File,
  mallOrderNo: string,
  evidenceType: InstallmentFileReceipt['evidenceType'],
  documentHash?: string
): InstallmentRequest<InstallmentFileReceipt> {
  const data = new FormData();
  data.append('file', file);
  data.append('mallOrderNo', mallOrderNo);
  data.append('evidenceType', evidenceType);
  if (documentHash) data.append('documentHash', documentHash);
  return shopRequest<InstallmentFileReceipt>({ url: '/resource/app/installment-files/upload', method: 'post', data, headers: { repeatSubmit: false } });
}

export function getInstallmentIdentity(orderNo: string, verificationRequestId: string): InstallmentRequest<InstallmentVerification> {
  return shopRequest<InstallmentVerification>({
    url: `${base}/${encodeURIComponent(orderNo)}/identity/${encodeURIComponent(verificationRequestId)}`,
    method: 'get'
  });
}

export function recoverInstallmentIdentity(orderNo: string, verificationRequestId: string): InstallmentRequest<InstallmentVerification> {
  return shopRequest<InstallmentVerification>({
    url: `${base}/${encodeURIComponent(orderNo)}/identity/${encodeURIComponent(verificationRequestId)}/recover`,
    method: 'post',
    data: {},
    headers: { repeatSubmit: false }
  });
}

export function submitInstallmentSupplement(orderNo: string, data: SubmitSupplementCommand): InstallmentRequest<InstallmentActionReceipt> {
  return shopRequest<InstallmentActionReceipt>({
    url: `${base}/${encodeURIComponent(orderNo)}/supplement/submit`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function getInstallmentSupplement(orderNo: string, requestId: string): InstallmentRequest<InstallmentActionReceipt> {
  return shopRequest<InstallmentActionReceipt>({ url: `${base}/${encodeURIComponent(orderNo)}/supplement/${encodeURIComponent(requestId)}`, method: 'get' });
}

export function confirmInstallmentPlan(orderNo: string, data: ConfirmPlanCommand): InstallmentRequest<InstallmentActionReceipt> {
  return shopRequest<InstallmentActionReceipt>({
    url: `${base}/${encodeURIComponent(orderNo)}/plan/confirm`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function signInstallmentContract(orderNo: string, data: SignContractCommand): InstallmentRequest<InstallmentActionReceipt> {
  return shopRequest<InstallmentActionReceipt>({
    url: `${base}/${encodeURIComponent(orderNo)}/contract/sign`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function reviseInstallmentContract(orderNo: string, data: ReviseContractCommand): InstallmentRequest<InstallmentActionReceipt> {
  return shopRequest<InstallmentActionReceipt>({
    url: `${base}/${encodeURIComponent(orderNo)}/contract/revise`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function revokeInstallmentConsent(orderNo: string, data: RevokeConsentCommand): InstallmentRequest<InstallmentActionReceipt> {
  return shopRequest<InstallmentActionReceipt>({
    url: `${base}/${encodeURIComponent(orderNo)}/consents/revoke`,
    method: 'post',
    data,
    headers: { isEncrypt: 'true', repeatSubmit: false }
  });
}

export function getInstallmentRepaymentPlan(orderNo: string): InstallmentRequest<InstallmentRepayPlan> {
  return shopRequest<InstallmentRepayPlan>({ url: `${base}/${encodeURIComponent(orderNo)}/repayment-plan`, method: 'get' });
}

export function getInstallmentContractContent(orderNo: string, contractId: number, contractVersion: number, temporary = true): InstallmentRequest<InstallmentContractContent> {
  return shopRequest<InstallmentContractContent>({
    url: `${base}/${encodeURIComponent(orderNo)}/contract/${contractId}/${contractVersion}`,
    method: 'get',
    params: { temporary }
  });
}

export function startInstallmentDownPayment(orderNo: string, data: StartDownPaymentCommand): InstallmentRequest<InstallmentPayment> {
  return shopRequest<InstallmentPayment>({
    url: `${base}/${encodeURIComponent(orderNo)}/down-payment`,
    method: 'post',
    data,
    headers: { repeatSubmit: false }
  });
}

export function startInstallmentRepayment(orderNo: string, data: StartRepaymentCommand): InstallmentRequest<InstallmentPayment> {
  return shopRequest<InstallmentPayment>({
    url: `${base}/${encodeURIComponent(orderNo)}/repayments`,
    method: 'post',
    data,
    headers: { repeatSubmit: false }
  });
}

export function getInstallmentPayments(orderNo: string, paymentType?: InstallmentPaymentType): InstallmentRequest<InstallmentPayment[]> {
  return shopRequest<InstallmentPayment[]>({
    url: `${base}/${encodeURIComponent(orderNo)}/payments`,
    method: 'get',
    params: paymentType ? { paymentType } : undefined
  });
}

export function getInstallmentPayment(orderNo: string, paymentNo: string): InstallmentRequest<InstallmentPayment> {
  return shopRequest<InstallmentPayment>({
    url: `${base}/${encodeURIComponent(orderNo)}/payments/${encodeURIComponent(paymentNo)}`,
    method: 'get'
  });
}

export function recoverInstallmentPayment(orderNo: string, paymentNo: string): InstallmentRequest<InstallmentPayment> {
  return shopRequest<InstallmentPayment>({
    url: `${base}/${encodeURIComponent(orderNo)}/payments/${encodeURIComponent(paymentNo)}/recover`,
    method: 'post',
    data: {},
    headers: { repeatSubmit: false }
  });
}
