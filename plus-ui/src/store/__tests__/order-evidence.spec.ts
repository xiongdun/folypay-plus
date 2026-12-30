import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { getStoreEvidenceAssets, storeApiGuard } from './api-test-imports';

vi.mock('@/store/utils/request', () => ({
  storeRequest: vi.fn((config: unknown) => Promise.resolve({ data: config })),
  publicUploadRequest: vi.fn((config: unknown) => Promise.resolve({ data: config }))
}));

const read = (relativePath: string) => readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8');

describe('订单影像前端入口', () => {
  beforeEach(() => vi.clearAllMocks());

  it('门店影像目录请求使用工作台实际路径并编码订单号', async () => {
    await getStoreEvidenceAssets('ORDER 1');
    expect(storeApiGuard).toHaveBeenCalledWith(expect.objectContaining({
      url: '/mall/store/workbench/orders/ORDER%201/evidence-assets',
      method: 'get'
    }));
  });

  it('门店订单详情与证据摘要接入共享画廊，不再直接拼接旧预览地址', () => {
    const summary = read('../components/EvidenceSummary.vue');
    expect(summary).toContain("import OrderEvidenceGallery from '@/components/OrderEvidenceGallery/index.vue'");
    expect(summary).toContain('getStoreEvidenceAssets');
    expect(summary).toContain('<OrderEvidenceGallery');
    expect(summary).toContain(':catalog="catalog"');
    expect(summary).not.toContain('getStoreEvidenceFileUrl');
    const detail = read('../views/order-detail.vue');
    expect(detail.match(/:evidence="workbench\.order\.evidence" :order-no="orderNo"/g)?.length).toBe(2);
  });

  it('后台订单详情仅在具备 mall:order:evidence:query 权限时请求影像接口', () => {
    const page = read('../../views/mall/order/index.vue');
    expect(page).toContain("checkPermi(['mall:order:evidence:query'])");
    expect(page).toContain('getOrderEvidenceAssets');
    expect(page).toContain('v-if="detail && canViewEvidence"');
    expect(page).toContain('<OrderEvidenceGallery');
    expect(page).toContain('if (canViewEvidence.value) loadEvidence(res.data.orderId);');
  });
});
