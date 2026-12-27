import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({ request: vi.fn() }));
vi.mock('@/shop/utils/shopRequest', () => ({ shopRequest: mocks.request }));

import {
  confirmInstallmentPlan,
  getInstallmentContractContent,
  getInstallmentRepaymentPlan,
  getInstallmentSupplement,
  submitInstallmentSupplement,
  getMyInstallments,
  revokeInstallmentConsent,
  reviseInstallmentContract,
  submitInstallmentApplication,
  uploadInstallmentFile,
  getInstallmentDrafts,
  getInstallmentIdentity,
  getInstallmentJourney,
  recoverInstallmentIdentity,
  reportInstallmentBehaviorEvents,
  reportInstallmentDevice,
  saveInstallmentDraft,
  signInstallmentContract,
  startInstallmentIdentity
} from '../api';
import { buildSubmitPayload } from '../model';
import { validApplication } from './fixtures';

describe('分期 REST 与实际控制器的路径契约', () => {
  beforeEach(() => {
    mocks.request.mockReset();
    mocks.request.mockImplementation(config => Promise.resolve({ data: config.data }));
  });

  it('查询旅程与草稿，首次草稿版本为 0 且 content 为字符串', async () => {
    await getInstallmentJourney('ORDER 1');
    await getInstallmentDrafts('ORDER 1');
    await saveInstallmentDraft('ORDER 1', 'PERSONAL', { content: '{}', version: 0 });
    expect(mocks.request.mock.calls.map(call => call[0].url)).toEqual([
      '/mall/app/installment/ORDER%201/journey',
      '/mall/app/installment/ORDER%201/drafts',
      '/mall/app/installment/ORDER%201/drafts/PERSONAL'
    ]);
    expect(mocks.request.mock.calls[2][0]).toMatchObject({ method: 'put', data: { content: '{}', version: 0 } });
  });

  it('设备与行为事件代理使用本人订单路径且不传客户身份', async () => {
    await reportInstallmentDevice('O1', { device: { deviceId: 'device-1', captureSource: 'H5', captureVersion: 'h5-1.0' } });
    await reportInstallmentBehaviorEvents('O1', {
      batchNo: 'B1', sessionId: 'S1', sourcePlatform: 'H5', sdkVersion: 'h5-1.0', deviceId: 'device-1',
      events: [{ eventNo: 'E1', eventType: 'PAGE_ENTER', pageCode: 'installment_form', eventTime: '2026-12-27T10:00:00.000', clientTime: '2026-12-27T10:00:00.000', attributes: {} }]
    });
    expect(mocks.request.mock.calls.map(call => call[0].url)).toEqual([
      '/mall/app/installment/O1/device', '/mall/app/installment/O1/behavior/events'
    ]);
    expect(mocks.request.mock.calls[0][0].data).toEqual({ device: expect.objectContaining({ captureSource: 'H5' }) });
    expect(mocks.request.mock.calls[0][0].data.device).not.toHaveProperty('rooted');
    expect(mocks.request.mock.calls[1][0].data).not.toHaveProperty('customerUserId');
    expect(mocks.request.mock.calls[1][0].data).not.toHaveProperty('consentId');
  });

  it('身份 start/get/recover 使用原请求号', async () => {
    await startInstallmentIdentity('O1', { verificationRequestId: 'V1', verificationType: 'OCR', evidenceResourceRef: 'oss://a', evidenceSha256: 'a'.repeat(64), documentHash: 'b'.repeat(64) });
    await getInstallmentIdentity('O1', 'V1');
    await recoverInstallmentIdentity('O1', 'V1');
    expect(mocks.request.mock.calls.map(call => call[0].url)).toEqual([
      '/mall/app/installment/O1/identity/start', '/mall/app/installment/O1/identity/V1', '/mall/app/installment/O1/identity/V1/recover'
    ]);
  });

  it('方案和合同使用实际 BO 字段', async () => {
    await confirmInstallmentPlan('O1', { confirmationRequestId: 'P1', planId: 'PLAN', planVersion: 2 });
    await signInstallmentContract('O1', { signRequestId: 'S1', contractId: 9, contractVersion: 3, evidenceResourceRef: 'oss://credit/contract/sign', evidenceSha256: 'c'.repeat(64) });
    expect(mocks.request.mock.calls[0][0]).toMatchObject({ url: '/mall/app/installment/O1/plan/confirm', data: { confirmationRequestId: 'P1', planId: 'PLAN', planVersion: 2 } });
    expect(mocks.request.mock.calls[1][0]).toMatchObject({ url: '/mall/app/installment/O1/contract/sign', data: { signRequestId: 'S1', contractId: 9, contractVersion: 3 } });
  });

  it('列表、submit、撤回、还款计划和合同内容使用最终路径', async () => {
    await getMyInstallments(2, 10);
    await submitInstallmentApplication('O1', { requestId: 'R1', application: buildSubmitPayload(validApplication(), 'R1') });
    await revokeInstallmentConsent('O1', { requestId: 'C1', consentType: 'BIOMETRIC' });
    await getInstallmentRepaymentPlan('O1');
    await getInstallmentContractContent('O1', 9, 3, true);
    expect(mocks.request.mock.calls.map(call => call[0].url)).toEqual([
      '/mall/app/installment/list', '/mall/app/installment/O1/submit', '/mall/app/installment/O1/consents/revoke',
      '/mall/app/installment/O1/repayment-plan', '/mall/app/installment/O1/contract/9/3'
    ]);
    expect(mocks.request.mock.calls[0][0].params).toEqual({ pageNum: 2, pageSize: 10 });
    expect(mocks.request.mock.calls[1][0].data.application.applyInfo.productId).toBeUndefined();
    expect(mocks.request.mock.calls[4][0].params).toEqual({ temporary: true });
  });

  it('补件提交与查单使用 itemCode、受控证据和原 requestId', async () => {
    const command = {
      requestId: 'SUP1', itemCode: 'INCOME', content: { note: 'Updated income' },
      evidenceRefs: [{ evidenceResourceRef: 'oss://credit/supplement/customer/order/file', evidenceSha256: 'd'.repeat(64) }]
    };
    await submitInstallmentSupplement('O1', command);
    await getInstallmentSupplement('O1', 'SUP1');
    expect(mocks.request.mock.calls[0][0]).toMatchObject({ url: '/mall/app/installment/O1/supplement/submit', method: 'post', data: command });
    expect(mocks.request.mock.calls[1][0]).toMatchObject({ url: '/mall/app/installment/O1/supplement/SUP1', method: 'get' });
  });

  it('受控合同修订使用 revisionRequestId 与当前版本', async () => {
    await reviseInstallmentContract('O1', { revisionRequestId: 'REV1', contractId: 9, contractVersion: 3, reason: 'Controlled correction' });
    expect(mocks.request.mock.calls[0][0]).toMatchObject({
      url: '/mall/app/installment/O1/contract/revise',
      data: { revisionRequestId: 'REV1', contractId: 9, contractVersion: 3, reason: 'Controlled correction' }
    });
  });

  it('客户上传只包含 file/order/evidenceType/hash，不传 customerId', async () => {
    const file = new File(['synthetic'], 'front.jpg', { type: 'image/jpeg' });
    await uploadInstallmentFile(file, 'O1', 'DOCUMENT_FRONT', 'b'.repeat(64));
    const config = mocks.request.mock.calls[0][0];
    expect(config.url).toBe('/resource/app/installment-files/upload');
    expect(config.data.get('mallOrderNo')).toBe('O1');
    expect(config.data.get('evidenceType')).toBe('DOCUMENT_FRONT');
    expect(config.data.get('documentHash')).toBe('b'.repeat(64));
    expect(config.data.get('customerId')).toBeNull();
    expect(config.data.get('file')).toBe(file);
  });
});
