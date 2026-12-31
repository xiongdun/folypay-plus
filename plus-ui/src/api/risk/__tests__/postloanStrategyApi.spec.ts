import { beforeEach, describe, expect, it, vi } from 'vitest';

const requestMock = vi.hoisted(() => vi.fn().mockResolvedValue({ code: 200, data: {} }));
vi.mock('@/utils/request', () => ({ default: requestMock }));

import { activatePostloanStrategy, approvePostloanStrategy, createPostloanStrategy, getPostloanStrategy, listPostloanStrategies, observePostloanStrategy, pausePostloanStrategy, previewPostloanStrategy, rejectPostloanStrategy, rollbackPostloanStrategy, stopPostloanStrategy } from '@/api/risk/postloan-strategy';

describe('贷后策略管理 API 契约', () => {
  beforeEach(() => requestMock.mockClear());

  it('列表详情试算与创建使用管理路径', async () => {
    await listPostloanStrategies({ pageNum: 1, pageSize: 20 });
    expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy/list', method: 'get' }));
    await getPostloanStrategy(11);
    expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy/11', method: 'get' }));
    await previewPostloanStrategy({ eventType: 'OVERDUE' } as never);
    expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy/preview', method: 'post' }));
    await createPostloanStrategy({ strategyCode: 'POSTLOAN' } as never);
    expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy', method: 'post' }));
  });

  it('审批发布暂停停止回滚与观察路径一致', async () => {
    const action = { reason: 'approved' };
    await approvePostloanStrategy(11, action); expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy/11/approve', method: 'post' }));
    await rejectPostloanStrategy(11, action); expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy/11/reject', method: 'post' }));
    await activatePostloanStrategy(11, { ...action, expectedChampionVersionId: 9 }); expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy/11/activate', method: 'post' }));
    await pausePostloanStrategy(11, action); expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy/11/pause', method: 'post' }));
    await stopPostloanStrategy(11, action); expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy/11/stop', method: 'post' }));
    await rollbackPostloanStrategy(11, action); expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy/11/rollback', method: 'post' }));
    await observePostloanStrategy(11, { limit: 20 }); expect(requestMock).toHaveBeenLastCalledWith(expect.objectContaining({ url: '/risk/postloan-strategy/11/observation', method: 'get' }));
  });
});
