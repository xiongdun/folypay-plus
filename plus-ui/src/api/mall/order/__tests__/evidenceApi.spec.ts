import { beforeEach, describe, expect, it, vi } from 'vitest';

const requestMock = vi.hoisted(() => vi.fn().mockResolvedValue({ code: 200, data: {} }));
vi.mock('@/utils/request', () => ({ default: requestMock }));

import { getOrderEvidenceAssets } from '@/api/mall/order';

describe('后台订单影像 API 契约', () => {
  beforeEach(() => requestMock.mockClear());

  it('使用订单详情影像目录路径', async () => {
    await getOrderEvidenceAssets('ORDER-9');
    expect(requestMock).toHaveBeenCalledWith({
      url: '/mall/order/ORDER-9/evidence-assets',
      method: 'get'
    });
  });
});
