import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useStoreUpload } from '@/store/stores/upload';
import { exchangeUploadTicket, getUploadEvidence, getUploadEvidenceFileUrl, saveUploadEvidence, uploadStoreEvidenceFile } from '@/store/api';
import { STORE_UPLOAD_SESSION_KEY } from '@/store/constants';
import { emptyEvidenceDraft } from '@/store/utils/evidence';
import { evidence, MemoryStorage } from './testUtils';

vi.mock('@/store/api', () => ({ exchangeUploadTicket: vi.fn(), getUploadEvidence: vi.fn(), getUploadEvidenceFileUrl: vi.fn(), saveUploadEvidence: vi.fn(), uploadStoreEvidenceFile: vi.fn() }));
const exchange = vi.mocked(exchangeUploadTicket);
const getEvidence = vi.mocked(getUploadEvidence);
const saveEvidence = vi.mocked(saveUploadEvidence);

function exchangeResult(orderNo = 'ORDER-1') {
  return { data: { uploadSession: 'short-session', expiresAt: new Date(Date.now() + 300000).toISOString(), orderNo, evidence: evidence(orderNo) } } as any;
}

describe('公开手机上传会话与恢复', () => {
  beforeEach(() => {
    vi.stubGlobal('localStorage', new MemoryStorage());
    vi.stubGlobal('sessionStorage', new MemoryStorage());
    setActivePinia(createPinia());
    vi.clearAllMocks();
    vi.mocked(getUploadEvidenceFileUrl).mockResolvedValue({ data: 'https://controlled.example/image' } as any);
  });

  it('兑换只建立绑定单订单的短会，保存的订单号不可被本地篡改', async () => {
    exchange.mockResolvedValue(exchangeResult());
    saveEvidence.mockResolvedValue({ data: { ...evidence(), version: 2 } } as any);
    const store = useStoreUpload();
    expect(await store.exchange('ticket')).toBe(true);
    expect(store.ready).toBe(true);
    expect(JSON.parse(sessionStorage.getItem(STORE_UPLOAD_SESSION_KEY) || '{}').uploadSession).toBe('short-session');
    store.draft.orderNo = 'OTHER';
    expect(await store.save()).toBe(false);
    expect(saveEvidence).not.toHaveBeenCalled();
  });

  it('兑换使用服务端绝对过期时间，跨时区保留有效短会', async () => {
    const epoch = Date.now() + 300000;
    exchange.mockResolvedValue({
      data: {
        uploadSession: 'short-session',
        expiresAt: '2026-12-28 04:50:00',
        expiresAtEpochMs: epoch,
        orderNo: 'ORDER-1',
        evidence: evidence('ORDER-1')
      }
    } as any);
    const store = useStoreUpload();
    expect(await store.exchange('ticket')).toBe(true);
    expect(store.ready).toBe(true);
    expect(store.expiresAtEpochMs).toBe(epoch);
    expect(JSON.parse(sessionStorage.getItem(STORE_UPLOAD_SESSION_KEY) || '{}').expiresAtEpochMs).toBe(epoch);
  });

  it('刷新后直接使用已有短会向服务端恢复，不重复兑换一次性 ticket', async () => {
    exchange.mockResolvedValue(exchangeResult());
    let store = useStoreUpload();
    await store.exchange('ticket');
    setActivePinia(createPinia());
    store = useStoreUpload();
    getEvidence.mockResolvedValue({ data: { ...evidence(), version: 3 } } as any);
    expect(await store.restore()).toBe(true);
    expect(exchange).toHaveBeenCalledTimes(1);
    expect(getEvidence).toHaveBeenCalledWith('short-session', 'ORDER-1');
    expect(store.draft.version).toBe(3);
  });

  it('空草稿不发送保存，服务端恢复不能跨订单', async () => {
    exchange.mockResolvedValue(exchangeResult());
    const store = useStoreUpload();
    await store.exchange('ticket');
    store.draft = emptyEvidenceDraft('ORDER-1');
    expect(await store.save()).toBe(false);
    expect(store.errorCode).toBe('EMPTY_DRAFT');
    expect(saveEvidence).not.toHaveBeenCalled();
    getEvidence.mockResolvedValue({ data: evidence('OTHER') } as any);
    expect(await store.restore()).toBe(false);
    expect(store.ready).toBe(false);
    expect(store.errorCode).toBe('FORBIDDEN');
  });

  it.each(['TICKET_USED', 'TICKET_REVOKED', 'TICKET_EXPIRED', 'UNAUTHORIZED'])('兑换拒绝 %s 时不保留历史短会', async code => {
    sessionStorage.setItem(STORE_UPLOAD_SESSION_KEY, JSON.stringify({ uploadSession: 'old', orderNo: 'OLD', expiresAt: new Date(Date.now() + 100000).toISOString() }));
    const store = useStoreUpload();
    exchange.mockRejectedValue(Object.assign(new Error(code), { status: 401, code }));
    expect(await store.exchange(code)).toBe(false);
    expect(store.ready).toBe(false);
    expect(store.uploadSession).toBe('');
    expect(sessionStorage.getItem(STORE_UPLOAD_SESSION_KEY)).toBeNull();
  });

  it('图片上传返回受控 resourceRef 后仍须保存草稿才确认版本', async () => {
    exchange.mockResolvedValue(exchangeResult());
    vi.mocked(uploadStoreEvidenceFile).mockResolvedValue({ data: { resourceRef: 'oss://store/evidence/ORDER-1/front-new', sha256: 'hash', evidenceType: 'FRONT', size: 100 } } as any);
    saveEvidence.mockResolvedValue({ data: { ...evidence(), version: 4 } } as any);
    const store = useStoreUpload();
    await store.exchange('ticket');
    const image = await store.uploadImage(new File(['image'], 'front.jpg', { type: 'image/jpeg' }), 'FRONT');
    expect(image?.resourceRef).toBe('oss://store/evidence/ORDER-1/front-new');
    expect(await store.save()).toBe(true);
    expect(vi.mocked(uploadStoreEvidenceFile)).toHaveBeenCalledWith('short-session', expect.any(File), 'FRONT', 'ORDER-1');
    expect(saveEvidence.mock.calls[0][1]).toMatchObject({ orderNo: 'ORDER-1', expectedVersion: 1, images: { FRONT: 'oss://store/evidence/ORDER-1/front-new' } });
  });

  it('前后台恢复同版本保留本地未保存输入，服务端更高版本或显式刷新才覆盖', async () => {
    exchange.mockResolvedValue(exchangeResult());
    getEvidence.mockResolvedValue({ data: { ...evidence(), version: 1 } } as any);
    const store = useStoreUpload();
    await store.exchange('ticket');
    store.draft.emergencyContactName = 'Typed locally';
    expect(await store.restore()).toBe(true);
    expect(store.draft.emergencyContactName).toBe('Typed locally');
    expect(await store.restore(true)).toBe(true);
    expect(store.draft.emergencyContactName).toBe('Contact');
    store.draft.emergencyContactName = 'Typed locally';
    getEvidence.mockResolvedValue({ data: { ...evidence(), emergencyContactName: 'Server v2', version: 2 } } as any);
    expect(await store.restore()).toBe(true);
    expect(store.draft.emergencyContactName).toBe('Server v2');
    expect(store.draft.version).toBe(2);
  });

  it('恢复/保存时服务端短会被吊销（业务失败消息）会清理会话并提示重新扫码', async () => {
    exchange.mockResolvedValue(exchangeResult());
    getEvidence.mockResolvedValue({ data: { ...evidence(), version: 2 } } as any);
    let store = useStoreUpload();
    await store.exchange('ticket');
    getEvidence.mockRejectedValue(new Error('上传会话无效、过期或不具备该订单动作权限'));
    expect(await store.restore()).toBe(false);
    expect(store.errorCode).toBe('EXPIRED');
    expect(store.uploadSession).toBe('');
    expect(store.ready).toBe(false);
    expect(sessionStorage.getItem(STORE_UPLOAD_SESSION_KEY)).toBeNull();

    setActivePinia(createPinia());
    exchange.mockResolvedValue(exchangeResult());
    store = useStoreUpload();
    await store.exchange('ticket');
    saveEvidence.mockRejectedValue(new Error('上传会话无效、过期或不具备该订单动作权限'));
    expect(await store.save()).toBe(false);
    expect(store.errorCode).toBe('EXPIRED');
    expect(store.uploadSession).toBe('');
    expect(store.ready).toBe(false);
  });
});
