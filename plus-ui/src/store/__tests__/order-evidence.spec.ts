import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fetchStoreEvidencePreview, getStoreEvidenceAssets, storeApiGuard } from './api-test-imports';

vi.mock('@/store/utils/request', () => ({
  storeRequest: vi.fn((config: unknown) => Promise.resolve({ data: config })),
  publicUploadRequest: vi.fn((config: unknown) => Promise.resolve({ data: config }))
}));

const read = (relativePath: string) => readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8');

describe('订单影像前端入口', () => {
  beforeEach(() => vi.clearAllMocks());

  it('门店影像目录与预览内容请求使用工作台实际路径并携带门店会话', async () => {
    await getStoreEvidenceAssets('ORDER 1');
    expect(storeApiGuard).toHaveBeenCalledWith(expect.objectContaining({
      url: '/mall/store/workbench/orders/ORDER%201/evidence-assets',
      method: 'get'
    }));
    await fetchStoreEvidencePreview('/resource/order-evidence/files/content?key=k1');
    expect(storeApiGuard).toHaveBeenLastCalledWith(expect.objectContaining({
      url: '/resource/order-evidence/files/content?key=k1',
      method: 'get',
      responseType: 'blob'
    }));
  });

  it('门店订单详情与证据摘要接入共享画廊，不再直接拼接旧预览地址', () => {
    const summary = read('../components/EvidenceSummary.vue');
    expect(summary).toContain("import OrderEvidenceGallery from '@/components/OrderEvidenceGallery/index.vue'");
    expect(summary).toContain('getStoreEvidenceAssets');
    expect(summary).toContain('<OrderEvidenceGallery');
    expect(summary).toContain(':catalog="catalog"');
    expect(summary).toContain(':fetch-preview="fetchStoreEvidencePreview"');
    expect(summary).not.toContain('getStoreEvidenceFileUrl');
    const detail = read('../views/order-detail.vue');
    expect(detail.match(/:evidence="workbench\.order\.evidence" :order-no="orderNo"/g)?.length).toBe(2);
  });

  it('后台订单列表查看跳转独立详情页，详情页仅在具备 mall:order:evidence:query 权限时请求影像接口', () => {
    const page = read('../../views/mall/order/index.vue');
    expect(page).toContain("router.push({ name: 'MallOrderDetail', params: { orderId: String(row.orderId) } })");
    expect(page).not.toContain('<el-dialog');
    expect(page).not.toContain('<OrderEvidenceGallery');
    expect(page).not.toContain('getOrderEvidenceAssets');
    const detailPage = read('../../views/mall/order/detail.vue');
    expect(detailPage).toContain("checkPermi(['mall:order:evidence:query'])");
    expect(detailPage).toContain('getOrderEvidenceAssets');
    expect(detailPage).toContain('fetchOrderEvidencePreview');
    expect(detailPage).toContain('v-if="canViewEvidence"');
    expect(detailPage).toContain('<OrderEvidenceGallery');
    expect(detailPage).toContain('if (detail.value && canViewEvidence.value) await loadEvidence');
    const router = read('../../router/index.ts');
    expect(router).toContain("path: '/mall/order/detail/:orderId'");
    expect(router).toContain("permissions: ['mall:order:query']");
    expect(router).toContain("name: 'MallOrderDetail'");
    expect(router).toContain("activeMenu: '/mall/order'");
  });
});
