import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';

const mocks = vi.hoisted(() => ({
  getJourney: vi.fn(),
  getDrafts: vi.fn(),
  saveDraft: vi.fn(),
  submitApplication: vi.fn(),
  uploadFile: vi.fn(),
  reportDevice: vi.fn(),
  reportBehaviorEvents: vi.fn(),
  revokeConsent: vi.fn(),
  getRepaymentPlan: vi.fn(),
  getContractContent: vi.fn(),
  submitSupplement: vi.fn(),
  getSupplement: vi.fn(),
  startIdentity: vi.fn(),
  getIdentity: vi.fn(),
  recoverIdentity: vi.fn(),
  confirmPlan: vi.fn(),
  signContract: vi.fn(),
  reviseContract: vi.fn(),
  replace: vi.fn(),
  removeToken: vi.fn()
}));

vi.mock('@/shop/installment/api', () => ({
  getInstallmentJourney: mocks.getJourney,
  getInstallmentDrafts: mocks.getDrafts,
  saveInstallmentDraft: mocks.saveDraft,
  submitInstallmentApplication: mocks.submitApplication,
  uploadInstallmentFile: mocks.uploadFile,
  reportInstallmentDevice: mocks.reportDevice,
  reportInstallmentBehaviorEvents: mocks.reportBehaviorEvents,
  revokeInstallmentConsent: mocks.revokeConsent,
  getInstallmentRepaymentPlan: mocks.getRepaymentPlan,
  getInstallmentContractContent: mocks.getContractContent,
  submitInstallmentSupplement: mocks.submitSupplement,
  getInstallmentSupplement: mocks.getSupplement,
  startInstallmentIdentity: mocks.startIdentity,
  getInstallmentIdentity: mocks.getIdentity,
  recoverInstallmentIdentity: mocks.recoverIdentity,
  confirmInstallmentPlan: mocks.confirmPlan,
  signInstallmentContract: mocks.signContract,
  reviseInstallmentContract: mocks.reviseContract
}));
vi.mock('@/router', () => ({ default: { currentRoute: { value: { fullPath: '/shop/installment/ORDER-1/draft' } }, replace: mocks.replace } }));
vi.mock('@/shop/router', () => ({ SHOP_LOGIN_PATH: '/shop/login' }));
vi.mock('@/shop/utils/auth', () => ({ removeShopToken: mocks.removeToken }));
vi.mock('@/shop/store/shop', () => ({ useShopStore: () => ({ apiLang: () => 'es' }) }));

import { useInstallmentStore } from '@/shop/store/installment';
import { makeJourney, makeVerification, validApplication } from './fixtures';
import type { InstallmentJourney } from '../types';

function deferred<T>() {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>(done => { resolve = done; });
  return { promise, resolve };
}

function journeyResponse(value: Partial<InstallmentJourney> = {}) {
  return { data: makeJourney(value) };
}

beforeEach(() => {
  setActivePinia(createPinia());
  for (const mock of Object.values(mocks)) mock.mockReset();
  mocks.getJourney.mockImplementation(() => Promise.resolve(journeyResponse()));
  mocks.getDrafts.mockResolvedValue({ data: [] });
  mocks.saveDraft.mockImplementation((_order, section, command) => Promise.resolve({
    data: { orderId: 1, section, content: command.content, version: Math.max(1, command.version + 1), readOnly: false }
  }));
  mocks.uploadFile.mockImplementation((_file, _order, evidenceType) => Promise.resolve({ data: {
    evidenceResourceRef: evidenceType === 'SIGNATURE' ? `oss://credit/contract/synthetic/${evidenceType}`
      : ['INCOME_DOCUMENT', 'IDENTITY_DOCUMENT', 'ADDRESS_DOCUMENT', 'EMPLOYMENT_DOCUMENT', 'OTHER_SUPPLEMENT'].includes(evidenceType)
        ? `oss://credit/supplement/synthetic/${evidenceType}` : `oss://credit/identity/synthetic/${evidenceType}`,
    evidenceSha256: 'a'.repeat(64), documentHash: 'b'.repeat(64), evidenceType, size: 10
  } }));
  mocks.submitApplication.mockImplementation((order, command) => Promise.resolve({ data: {
    mallOrderNo: order, creditApplyNo: 'CREDIT-1', requestId: command.requestId, status: 'ACCEPTED', duplicated: false
  } }));
  mocks.revokeConsent.mockImplementation((_order, command) => Promise.resolve({ data: {
    actionRequestId: command.requestId, status: 'SUCCESS', actionType: 'CONSENT_REVOKE'
  } }));
  mocks.submitSupplement.mockImplementation((_order, command) => Promise.resolve({ data: {
    actionRequestId: command.requestId, itemCode: command.itemCode, status: 'UNKNOWN', actionType: 'SUPPLEMENT_SUBMIT', reviewStatus: 'PROCESSING'
  } }));
  mocks.getSupplement.mockImplementation((_order, id) => Promise.resolve({ data: {
    actionRequestId: id, status: 'SUCCESS', actionType: 'SUPPLEMENT_SUBMIT', reviewStatus: 'PASS'
  } }));
  mocks.getRepaymentPlan.mockResolvedValue({ data: { mallOrderNo: 'ORDER-1', loanStatus: 'NOT_DISBURSED', schedules: [], queriedAt: '2026-12-19T10:00:00' } });
  mocks.getContractContent.mockResolvedValue({ data: { contractId: 9, contractVersion: 3, downloadUrl: 'https://files.example/signed-url', expireTime: '2099-01-01T00:00:00' } });
});

afterEach(() => {
  vi.useRealTimers();
});

describe('旅程 store：服务端恢复、订单隔离与会话', () => {
  it('刷新/跨设备恢复服务端步骤，本地较前进度不会触发草稿或成功页', async () => {
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'RISK', riskStatus: 'PROCESSING', allowedActions: ['QUERY_RISK'], version: 4 }));
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    expect(await store.load()).toBe(true);
    expect(store.journey?.currentStep).toBe('RISK');
    expect(mocks.getDrafts).not.toHaveBeenCalled();
  });

  it('迟到的旧风险响应不能覆盖较新的方案状态', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    const risk = deferred<{ data: InstallmentJourney }>();
    const plan = deferred<{ data: InstallmentJourney }>();
    mocks.getJourney.mockReset();
    mocks.getJourney.mockReturnValueOnce(risk.promise).mockReturnValueOnce(plan.promise);
    const first = store.refresh({ drafts: false });
    const second = store.refresh({ drafts: false });
    plan.resolve(journeyResponse({ currentStep: 'PLAN', version: 3 }) as { data: InstallmentJourney });
    await second;
    risk.resolve(journeyResponse({ currentStep: 'RISK', version: 2 }) as { data: InstallmentJourney });
    await first;
    expect(store.journey?.currentStep).toBe('PLAN');
    expect(store.journey?.version).toBe(3);
  });

  it('较低服务端版本不能覆盖当前投影', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'PLAN', version: 5 }));
    await store.load();
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'RISK', version: 4 }));
    await store.refresh({ drafts: false });
    expect(store.journey?.currentStep).toBe('PLAN');
  });

  it('新订单清理旧订单的敏感资料、回执和验证请求状态', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    store.application = validApplication();
    store.activate('ORDER-2');
    expect(store.application.customerInfo.curp).toBe('');
    expect(store.application.documents).toEqual([]);
    expect(store.journey).toBeUndefined();
    expect(store.lastActionReceipt).toBeUndefined();
    await store.load();
    expect(mocks.getJourney).toHaveBeenLastCalledWith('ORDER-2');
  });

  it('会话过期清理内存并保留安全商城 redirect', async () => {
    mocks.getJourney.mockRejectedValue({ status: 401, message: 'expired' });
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    store.application = validApplication();
    await store.load();
    expect(mocks.removeToken).toHaveBeenCalled();
    expect(store.application.customerInfo.curp).toBe('');
    expect(store.orderNo).toBe('');
    expect(mocks.replace).toHaveBeenCalledWith({ path: '/shop/login', query: { redirect: encodeURIComponent('/shop/installment/ORDER-1/draft') } });
  });
});

describe('分步草稿、校验、授权与证件', () => {
  it('恢复 JSON 草稿，版本冲突后需显式恢复服务端版本', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    mocks.saveDraft.mockRejectedValue({ message: '草稿版本冲突,请刷新后重试' });
    expect(await store.saveSection('PERSONAL')).toBe(false);
    expect(store.draftConflict).toBe(true);
    mocks.getDrafts.mockResolvedValue({ data: [{ orderId: 1, section: 'PERSONAL', content: JSON.stringify({ customerName: 'Recovered', curp: 'GODE561231HDFRRN09' }), version: 2, readOnly: false }] });
    await store.recoverDraft();
    expect(store.application.customerInfo.customerName).toBe('Recovered');
    expect(store.draftVersions.PERSONAL).toBe(2);
    expect(store.draftConflict).toBe(false);
  });

  it('已有草稿不能被只有默认值的空表单覆盖', async () => {
    mocks.getDrafts.mockResolvedValue({ data: [{ orderId: 1, section: 'PERSONAL', content: JSON.stringify({ customerName: 'Saved' }), version: 1, readOnly: false }] });
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    for (const key of Object.keys(store.application.customerInfo) as (keyof typeof store.application.customerInfo)[]) {
      if (typeof store.application.customerInfo[key] === 'string') Object.assign(store.application.customerInfo, { [key]: '' });
    }
    mocks.saveDraft.mockClear();
    expect(await store.saveSection('PERSONAL')).toBe(false);
    expect(store.errorCode).toBe('EMPTY_DRAFT');
    expect(mocks.saveDraft).not.toHaveBeenCalled();
  });

  it('重复正式点击只保存一轮且仅提交一次，按服务端回执恢复', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    store.application = validApplication();
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'SUBMITTING', allowedActions: ['SUBMIT_PROFILE', 'RETRY_QUERY'], submissionStatus: 'ACCEPTED' }));
    const first = store.submitApplication();
    const second = store.submitApplication();
    const results = await Promise.all([first, second]);
    expect(store.errorCode).toBe('');
    expect(results).toEqual([true, true]);
    expect(mocks.saveDraft).toHaveBeenCalledTimes(7);
    expect(mocks.submitApplication).toHaveBeenCalledTimes(1);
    const command = mocks.submitApplication.mock.calls[0][1];
    expect(command.application.header).toMatchObject({ seqNo: command.requestId, channel: 'MALL_H5' });
    expect(command.application.applyInfo.productId).toBeUndefined();
    expect(command.application.documents[0].evidenceSha256).toBeUndefined();
    expect(store.journey?.currentStep).toBe('SUBMITTING');
  });

  it('提交携带浏览器基础设备信号，并按已保存行为授权上报事件，上报失败不阻断提交', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    store.application = validApplication();
    store.application.consents.push({
      consentType: 'BEHAVIOR_EVENT', noticeVersion: '1.0', consentMethod: 'EXPRESS', consentTime: '2026-12-19T10:00:00Z'
    });
    store.startBehaviorTracking();
    store.trackBehaviorFieldChange('customerInfo-mobile');
    store.trackBehaviorCopyPaste();
    mocks.reportBehaviorEvents.mockRejectedValueOnce(new Error('behavior collection disabled'));
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'SUBMITTING', allowedActions: ['SUBMIT_PROFILE', 'RETRY_QUERY'], submissionStatus: 'ACCEPTED' }));

    expect(await store.submitApplication()).toBe(true);

    const command = mocks.submitApplication.mock.calls[0][1];
    expect(command.application.device).toMatchObject({ captureSource: 'H5', captureVersion: 'h5-1.0' });
    expect(command.application.device).not.toHaveProperty('rooted');
    expect(command.application.device).not.toHaveProperty('emulator');
    expect(mocks.reportDevice).toHaveBeenCalledWith('ORDER-1', { device: expect.objectContaining({ captureSource: 'H5' }) });
    expect(mocks.reportBehaviorEvents).toHaveBeenCalledTimes(1);
    const batch = mocks.reportBehaviorEvents.mock.calls[0][1];
    expect(batch).toMatchObject({ sourcePlatform: 'H5', sdkVersion: 'h5-1.0' });
    expect(batch.deviceId).toBe(command.application.device.deviceId);
    expect(batch.events.map((item: any) => item.eventType)).toEqual(['PAGE_ENTER', 'FIELD_CHANGE', 'COPY_PASTE']);
    expect(batch.events[0].attributes.durationMs).toBeGreaterThanOrEqual(0);
  });

  it('未勾选行为采集授权时不上报行为事件但设备仍随提交携带', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    store.application = validApplication();
    store.startBehaviorTracking();
    store.trackBehaviorFieldChange('customerInfo-mobile');

    expect(await store.submitApplication()).toBe(true);

    expect(mocks.reportDevice).toHaveBeenCalledTimes(1);
    expect(mocks.reportBehaviorEvents).not.toHaveBeenCalled();
    expect(mocks.submitApplication.mock.calls[0][1].application.device).toBeTruthy();
  });

  it('提交超时后用原 requestId 恢复，UNKNOWN 不显示正式成功', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    store.application = validApplication();
    mocks.submitApplication.mockRejectedValueOnce(new Error('timeout'));
    expect(await store.submitApplication()).toBe(false);
    mocks.submitApplication.mockImplementation((order, command) => Promise.resolve({ data: {
      mallOrderNo: order, creditApplyNo: 'CREDIT-1', requestId: command.requestId, status: 'UNKNOWN', duplicated: true
    } }));
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'SUBMITTING', allowedActions: ['RETRY_QUERY'], submissionStatus: 'UNKNOWN' }));
    expect(await store.submitApplication()).toBe(true);
    const calls = mocks.submitApplication.mock.calls;
    expect(calls[0][1].requestId).toBe(calls[1][1].requestId);
    expect(store.lastSubmission?.status).toBe('UNKNOWN');
    expect(store.journey?.currentStep).toBe('SUBMITTING');
  });

  it('字段错误可定位，授权撤回只在草稿可编辑时生效', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    expect(await store.submitApplication()).toBe(false);
    expect(store.errorCode).toBe('VALIDATION_FAILED');
    expect(store.lastErrorField).toBe('customerInfo.customerName');
    expect(await store.grantConsent('BIOMETRIC', '1.0')).toBe(true);
    expect(store.application.consents).toHaveLength(1);
    expect(await store.revokeConsent('BIOMETRIC')).toBe(true);
    expect(store.application.consents).toHaveLength(0);
    store.journey = makeJourney({ currentStep: 'IDENTITY', allowedActions: ['START_IDENTITY'] });
    expect(await store.revokeConsent('BIOMETRIC')).toBe(false);
    expect(store.errorCode).toBe('CONSENT_REVOKE_UNAVAILABLE');
  });

  it('正式申请中的授权撤回使用独立幂等号，SUCCESS 后才确认', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'IDENTITY', allowedActions: ['REVOKE_CONSENT'] }));
    await store.load();
    store.application.consents = [{ consentType: 'BIOMETRIC', noticeVersion: '1.0', consentMethod: 'EXPRESS', consentTime: '2026-12-19' }];
    expect(await store.revokeConsent('BIOMETRIC')).toBe(true);
    expect(mocks.revokeConsent).toHaveBeenCalledWith('ORDER-1', { requestId: expect.stringMatching(/^consent-/), consentType: 'BIOMETRIC' });
    expect(store.application.consents).toEqual([]);
  });

  it('受控上传返回 oss 引用和哈希，替换证件同时移除旧 OCR', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    store.journey = makeJourney({ verifications: [makeVerification('OCR', { status: 'PASS' }), makeVerification('LIVENESS', { status: 'PASS' })] });
    expect(await store.uploadDocument(new File(['synthetic'], 'front.jpg', { type: 'image/jpeg' }), 'INE_FRONT')).toBe(true);
    expect(mocks.uploadFile).toHaveBeenCalledWith(expect.any(File), 'ORDER-1', 'DOCUMENT_FRONT', undefined);
    expect(store.application.documents[0]).toMatchObject({ fileUrl: 'oss://credit/identity/synthetic/DOCUMENT_FRONT', evidenceSha256: 'a'.repeat(64), documentHash: 'b'.repeat(64) });
    expect(store.journey.verifications.map(item => item.verificationType)).toEqual(['LIVENESS']);
  });
});

describe('身份验证、轮询、方案与合同命令', () => {
  it('OCR 缺引用或哈希时不调用供应商，处理中重复发起保持原请求号', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getJourney.mockImplementation(() => Promise.resolve(journeyResponse({
      currentStep: 'IDENTITY', allowedActions: ['START_IDENTITY', 'RECOVER_IDENTITY'],
      verifications: mocks.startIdentity.mock.calls.map(call => makeVerification(call[1].verificationType, { verificationRequestId: call[1].verificationRequestId }))
    })));
    await store.load();
    expect(await store.startVerification('OCR')).toBe(false);
    expect(mocks.startIdentity).not.toHaveBeenCalled();
    mocks.startIdentity.mockImplementation((_order, command) => Promise.resolve({ data: makeVerification(command.verificationType, { verificationRequestId: command.verificationRequestId }) }));
    expect(await store.startVerification('LIVENESS')).toBe(true);
    expect(await store.startVerification('LIVENESS')).toBe(true);
    expect(mocks.startIdentity).toHaveBeenCalledTimes(2);
    expect(mocks.startIdentity.mock.calls[0][1].verificationRequestId).toBe(mocks.startIdentity.mock.calls[1][1].verificationRequestId);
  });

  it('技术失败按原请求号 recover，其他订单归属的回执被拒绝', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'IDENTITY', allowedActions: ['START_IDENTITY', 'RECOVER_IDENTITY'] }));
    await store.load();
    mocks.recoverIdentity.mockResolvedValue({ data: makeVerification('OCR', { status: 'PASS', version: 2 }) });
    expect(await store.recoverVerification('verify-OCR')).toBe(true);
    expect(mocks.recoverIdentity).toHaveBeenCalledWith('ORDER-1', 'verify-OCR');
    mocks.startIdentity.mockResolvedValue({ data: makeVerification('LIVENESS', { mallOrderNo: 'OTHER' }) });
    expect(await store.startVerification('LIVENESS')).toBe(false);
    expect(store.journey?.verifications.filter(item => item.mallOrderNo === 'OTHER')).toEqual([]);
  });

  it('轮询在处理中达到上限后终止，可重新进入恢复', async () => {
    vi.useFakeTimers();
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'RISK', riskStatus: 'PROCESSING', allowedActions: ['QUERY_RISK'] }));
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    expect(store.polling).toBe(true);
    await vi.advanceTimersByTimeAsync(60_000);
    expect(mocks.getJourney).toHaveBeenCalledTimes(21);
    expect(store.polling).toBe(false);
    expect(store.pollingExhausted).toBe(true);
  });

  it('重复确认方案只有一次在途命令，SUCCESS 后重新查询投影', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'PLAN', allowedActions: ['CONFIRM_PLAN'], planId: 'P1', planVersion: 2 }));
    await store.load();
    const pending = deferred<{ data: { actionRequestId: string; status: string; actionType: string } }>();
    mocks.confirmPlan.mockImplementation((_order, command) => pending.promise);
    const first = store.confirmPlan('P1', 2);
    const second = store.confirmPlan('P1', 2);
    expect(await second).toBe(false);
    const command = mocks.confirmPlan.mock.calls[0][1];
    pending.resolve({ data: { actionRequestId: command.confirmationRequestId, status: 'SUCCESS', actionType: 'CONFIRM_PLAN' } });
    expect(await first).toBe(true);
    expect(mocks.confirmPlan).toHaveBeenCalledTimes(1);
    expect(command).toMatchObject({ planId: 'P1', planVersion: 2 });
  });

  it('方案过期可恢复提示，PROCESSING 签署不算成功且重试保持签署号', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'PLAN', allowedActions: ['CONFIRM_PLAN'], planId: 'P1', planVersion: 2 }));
    await store.load();
    mocks.confirmPlan.mockRejectedValue({ code: 'PLAN_EXPIRED' });
    expect(await store.confirmPlan('P1', 2)).toBe(false);
    expect(store.planExpired).toBe(true);

    store.journey = makeJourney({ currentStep: 'CONTRACT', allowedActions: ['SIGN_CONTRACT'], contractId: 9, contractVersion: 3, contractStatus: 'SIGNING' });
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'CONTRACT', allowedActions: ['SIGN_CONTRACT'], contractId: 9, contractVersion: 3, contractStatus: 'SIGNING' }));
    mocks.signContract.mockImplementation((_order, command) => Promise.resolve({ data: { actionRequestId: command.signRequestId, status: 'PROCESSING', actionType: 'SIGN_CONTRACT' } }));
    expect(await store.signContract(9, 3, 'oss://credit/contract/synthetic/sign', 'a'.repeat(64))).toBe(false);
    expect(await store.signContract(9, 3, 'oss://credit/contract/synthetic/sign', 'a'.repeat(64))).toBe(false);
    expect(mocks.signContract.mock.calls[0][1].signRequestId).toBe(mocks.signContract.mock.calls[1][1].signRequestId);
    expect(store.signed).toBe(false);
  });

  it('重复签署并发被阻止，非法签约证据不发送请求', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'CONTRACT', allowedActions: ['SIGN_CONTRACT'], contractId: 9, contractVersion: 3 }));
    await store.load();
    expect(await store.signContract(9, 3, 'https://public.example/sign', 'bad')).toBe(false);
    expect(mocks.signContract).not.toHaveBeenCalled();
    const pending = deferred<{ data: { actionRequestId: string; status: string; actionType: string } }>();
    mocks.signContract.mockImplementation(() => pending.promise);
    const first = store.signContract(9, 3, 'oss://credit/contract/synthetic/sign', 'a'.repeat(64));
    expect(await store.signContract(9, 3, 'oss://credit/contract/synthetic/sign', 'a'.repeat(64))).toBe(false);
    const command = mocks.signContract.mock.calls[0][1];
    pending.resolve({ data: { actionRequestId: command.signRequestId, status: 'SUCCESS', actionType: 'SIGN_CONTRACT' } });
    expect(await first).toBe(true);
    expect(mocks.signContract).toHaveBeenCalledTimes(1);
  });

  it('签名和补件使用受控上传，UNKNOWN 后只按原 requestId 查单恢复', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'CONTRACT', allowedActions: ['SIGN_CONTRACT'], contractId: 9, contractVersion: 3 }));
    await store.load();
    expect((await store.uploadSignature(new File(['sign'], 'sign.jpg', { type: 'image/jpeg' })))?.evidenceType).toBe('SIGNATURE');

    const requirement = { itemCode: 'INCOME', dueTime: '2026-12-20T00:00:00', status: 'WAITING_SUPPLEMENT', expired: false };
    store.journey = makeJourney({ currentStep: 'SUPPLEMENT', allowedActions: ['SUBMIT_SUPPLEMENT'], requiredSupplements: [requirement] });
    const file = new File(['doc'], 'income.jpg', { type: 'image/jpeg' });
    expect(await store.uploadSupplement(requirement, file)).toBe(false);
    expect(mocks.uploadFile).toHaveBeenLastCalledWith(expect.any(File), 'ORDER-1', 'INCOME_DOCUMENT', undefined);
    expect(mocks.startIdentity).not.toHaveBeenCalled();
    const command = mocks.submitSupplement.mock.calls[0][1];
    expect(command).toMatchObject({
      itemCode: 'INCOME', content: {},
      evidenceRefs: [{ evidenceResourceRef: 'oss://credit/supplement/synthetic/INCOME_DOCUMENT', evidenceSha256: 'a'.repeat(64) }]
    });
    expect(store.lastSubmission).toBeUndefined();
    expect(store.lastActionReceipt?.status).toBe('UNKNOWN');
    expect(store.supplementRequestIds.INCOME).toBe(command.requestId);

    expect(await store.uploadSupplement(requirement, file)).toBe(true);
    expect(mocks.submitSupplement).toHaveBeenCalledTimes(1);
    expect(mocks.getSupplement).toHaveBeenCalledWith('ORDER-1', command.requestId);
    expect(store.supplementRequestIds.INCOME).toBeUndefined();
  });

  it('补件支持结构化 content，空内容拒绝且不上传', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    const requirement = { itemCode: 'IDENTITY', status: 'WAITING_SUPPLEMENT', expired: false };
    store.journey = makeJourney({ currentStep: 'SUPPLEMENT', allowedActions: ['SUBMIT_SUPPLEMENT'], requiredSupplements: [requirement] });
    expect(await store.uploadSupplement(requirement, undefined, {})).toBe(false);
    expect(store.errorCode).toBe('SUPPLEMENT_CONTENT_REQUIRED');
    expect(mocks.submitSupplement).not.toHaveBeenCalled();
    expect(await store.uploadSupplement(requirement, undefined, { note: 'Updated identity information' })).toBe(false);
    expect(mocks.uploadFile).not.toHaveBeenCalled();
    expect(mocks.submitSupplement.mock.calls[0][1]).toMatchObject({
      itemCode: 'IDENTITY', content: { note: 'Updated identity information' }, evidenceRefs: []
    });
    expect(store.lastActionReceipt?.status).toBe('UNKNOWN');
  });

  it('补件重复点击只有一次在途上传与提交，迟到异号回执不算成功', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    const requirement = { itemCode: 'INCOME', status: 'WAITING_SUPPLEMENT', expired: false };
    store.journey = makeJourney({ currentStep: 'SUPPLEMENT', allowedActions: ['SUBMIT_SUPPLEMENT'], requiredSupplements: [requirement] });
    const pending = deferred<{ data: { actionRequestId: string; status: string; actionType: string } }>();
    mocks.submitSupplement.mockImplementation(() => pending.promise);
    const file = new File(['doc'], 'income.jpg', { type: 'image/jpeg' });
    const first = store.uploadSupplement(requirement, file);
    expect(await store.uploadSupplement(requirement, file)).toBe(false);
    const command = mocks.submitSupplement.mock.calls[0][1];
    pending.resolve({ data: { actionRequestId: command.requestId, status: 'UNKNOWN', actionType: 'SUPPLEMENT_SUBMIT' } });
    expect(await first).toBe(false);
    expect(mocks.uploadFile).toHaveBeenCalledTimes(1);
    expect(mocks.submitSupplement).toHaveBeenCalledTimes(1);

    mocks.getSupplement.mockResolvedValue({ data: { actionRequestId: 'OTHER-REQUEST', status: 'SUCCESS', actionType: 'SUPPLEMENT_SUBMIT' } });
    expect(await store.recoverSupplement(command.requestId)).toBe(false);
    expect(store.lastActionReceipt).toBeUndefined();
    expect(store.supplementRequestIds.INCOME).toBe(command.requestId);
  });

  it('补件到期或未知 itemCode 不上传、不发起重评', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    await store.load();
    const expired = { itemCode: 'INCOME', status: 'TIMEOUT', expired: true };
    store.journey = makeJourney({ currentStep: 'SUPPLEMENT', allowedActions: ['SUBMIT_SUPPLEMENT'], requiredSupplements: [expired] });
    expect(await store.uploadSupplement(expired, new File(['doc'], 'income.jpg', { type: 'image/jpeg' }))).toBe(false);
    expect(store.errorCode).toBe('SUPPLEMENT_EXPIRED');
    const unknown = { itemCode: 'UNMAPPED', status: 'WAITING_SUPPLEMENT', expired: false };
    store.journey = makeJourney({ currentStep: 'SUPPLEMENT', allowedActions: ['SUBMIT_SUPPLEMENT'], requiredSupplements: [unknown] });
    expect(await store.uploadSupplement(unknown, new File(['doc'], 'other.jpg', { type: 'image/jpeg' }))).toBe(false);
    expect(store.errorCode).toBe('SUPPLEMENT_UNAVAILABLE');
    expect(mocks.uploadFile).not.toHaveBeenCalled();
    expect(mocks.submitSupplement).not.toHaveBeenCalled();
    expect(mocks.startIdentity).not.toHaveBeenCalled();
  });

  it('NOT_DISBURSED 强制空还款计划，临时合同地址校验归属和有效期', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'REPAYMENT', orderStatus: 'REPAYING', allowedActions: ['VIEW_REPAYMENT'] }));
    await store.load();
    mocks.getRepaymentPlan.mockResolvedValue({ data: {
      mallOrderNo: 'ORDER-1', loanStatus: 'NOT_DISBURSED', queriedAt: '2026-12-19',
      schedules: [{ period: 1, principal: 100, interest: 1, fee: 0, tax: 0, remainAmount: 101 }]
    } });
    expect(await store.loadRepaymentPlan()).toBe(true);
    expect(store.repaymentPlan?.schedules).toEqual([]);

    store.journey = makeJourney({ currentStep: 'CONTRACT', allowedActions: ['VIEW_CONTRACT'], contractId: 9, contractVersion: 3 });
    expect((await store.getContractContent())?.downloadUrl).toBe('https://files.example/signed-url');
    mocks.getContractContent.mockResolvedValue({ data: { contractId: 9, contractVersion: 3, downloadUrl: 'https://files.example/expired', expireTime: '2020-01-01' } });
    expect(await store.getContractContent()).toBeUndefined();
    expect(store.errorCode).toBe('CONTRACT_URL_EXPIRED');
  });

  it('受控修订并发只受理一次，REVISION_PENDING 后按最新版本恢复方案与重签', async () => {
    const store = useInstallmentStore();
    store.activate('ORDER-1');
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'DELIVERY', allowedActions: ['REVISE_CONTRACT'], contractId: 9, contractVersion: 3, contractStatus: 'SIGNED' }));
    await store.load();
    expect(await store.reviseContract('')).toBe(false);
    expect(mocks.reviseContract).not.toHaveBeenCalled();
    const pending = deferred<{ data: { actionRequestId: string; status: string; actionType: string; contractVersion: number } }>();
    mocks.reviseContract.mockImplementation(() => pending.promise);
    const first = store.reviseContract('Correct customer address');
    expect(await store.reviseContract('Duplicate revision')).toBe(false);
    const command = mocks.reviseContract.mock.calls[0][1];
    pending.resolve({ data: { actionRequestId: command.revisionRequestId, status: 'REVISION_PENDING', actionType: 'CONTRACT_REVISION', contractVersion: 4 } });
    mocks.getJourney.mockResolvedValue(journeyResponse({ currentStep: 'PLAN', allowedActions: ['CONFIRM_PLAN'], contractId: 9, contractVersion: 4, contractStatus: 'REVISION_PENDING', version: 2 }));
    expect(await first).toBe(true);
    expect(mocks.reviseContract).toHaveBeenCalledTimes(1);
    expect(command).toMatchObject({ contractId: 9, contractVersion: 3, reason: 'Correct customer address' });
    expect(store.journey).toMatchObject({ currentStep: 'PLAN', contractVersion: 4, contractStatus: 'REVISION_PENDING' });
    expect(store.signed).toBe(false);
  });
});
