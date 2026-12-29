import { beforeEach, describe, expect, it, vi } from 'vitest';

const requestMock = vi.hoisted(() => vi.fn().mockResolvedValue({ code: 200, data: {} }));
vi.mock('@/utils/request', () => ({ default: requestMock }));

import { getMallCollectionOrder, listMallCollectionOrder } from '@/api/mall/collectionOrder';

const lastRequest = () => requestMock.mock.calls[requestMock.mock.calls.length - 1][0];

beforeEach(() => requestMock.mockClear());

describe('商城全款收款运营 API 契约', () => {
  it('使用商城前缀的只读列表与详情路径', async () => {
    const query = {
      businessNo: 'MSB061', sourceType: 'ONLINE', status: 'SUCCESS', channel: 'CARD',
      provider: 'MALL_MOCK', beginTime: '2026-12-29 00:00:00', endTime: '2026-12-30 00:00:00',
      pageNum: 1, pageSize: 10
    };
    await listMallCollectionOrder(query);
    expect(lastRequest()).toMatchObject({ url: '/mall/collection/order/list', method: 'get', params: query });
    await getMallCollectionOrder(1001);
    expect(lastRequest()).toMatchObject({ url: '/mall/collection/order/1001', method: 'get' });
  });
});
