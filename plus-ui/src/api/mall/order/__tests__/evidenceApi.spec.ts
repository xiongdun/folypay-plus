import { beforeEach, describe, expect, it, vi } from 'vitest';

const requestMock = vi.hoisted(() => vi.fn().mockResolvedValue({ code: 200, data: {} }));
vi.mock('@/utils/request', () => ({ default: requestMock }));

import { fetchOrderEvidencePreview, getOrderEvidenceAssets } from '@/api/mall/order';

describe('后台订单影像 API 契约', () => {
  beforeEach(() => requestMock.mockClear());

  it('使用订单详情影像目录路径', async () => {
    await getOrderEvidenceAssets('ORDER-9');
    expect(requestMock).toHaveBeenCalledWith({
      url: '/mall/order/ORDER-9/evidence-assets',
      method: 'get'
    });
  });

  it('影像内容通过后台会话以 blob 读取', async () => {
    await fetchOrderEvidencePreview('/resource/order-evidence/files/content?key=k1');
    expect(requestMock).toHaveBeenCalledWith({
      url: '/resource/order-evidence/files/content?key=k1',
      method: 'get',
      responseType: 'blob'
    });
  });
});
