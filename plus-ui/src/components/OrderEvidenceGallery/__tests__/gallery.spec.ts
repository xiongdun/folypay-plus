import { describe, expect, it } from 'vitest';
import {
  assetDisplayState,
  assetPreviewUrl,
  assetUnavailableReason,
  availableAssets,
  isEmptyCatalog,
  orderedCategories,
  previewUrls,
  reasonLabelKey
} from '@/components/OrderEvidenceGallery/model';
import type { OrderEvidenceCatalog } from '@/types/orderEvidence';
import { resolveEvidencePreviewUrl } from '@/utils/orderEvidence';

function catalog(): OrderEvidenceCatalog {
  return {
    orderNo: 'ORDER-1',
    categories: [
      {
        category: 'VEHICLE',
        items: [
          { category: 'VEHICLE', code: 'STAMP', state: 'AVAILABLE', previewUrl: '/resource/order-evidence/files/content?key=s' },
          { category: 'VEHICLE', code: 'FRONT', state: 'UNAVAILABLE', unavailableReason: 'MISSING' }
        ]
      },
      {
        category: 'IDENTITY_DOCUMENT',
        items: [
          { category: 'IDENTITY_DOCUMENT', code: 'INE_FRONT', state: 'AVAILABLE', previewUrl: 'https://gateway.example/resource/order-evidence/files/content?key=f' },
          { category: 'IDENTITY_DOCUMENT', code: 'INE_BACK', state: 'UNAVAILABLE', unavailableReason: 'UNSUPPORTED' }
        ]
      },
      {
        category: 'LIVENESS',
        items: [
          { category: 'LIVENESS', code: 'LIVENESS', state: 'UNAVAILABLE', unavailableReason: 'MOCK_PLACEHOLDER' },
          { category: 'LIVENESS', code: 'FACE_MATCH', state: 'UNAVAILABLE', unavailableReason: 'MOCK_PLACEHOLDER' }
        ]
      }
    ]
  };
}

describe('订单影像预览地址解析', () => {
  it('绝对地址保持原样，不被拼接网关前缀', () => {
    expect(resolveEvidencePreviewUrl('https://gateway.example/resource/x?key=1', '/prod-api')).toBe('https://gateway.example/resource/x?key=1');
    expect(resolveEvidencePreviewUrl('http://10.0.0.1:9200/resource/x', '/prod-api')).toBe('http://10.0.0.1:9200/resource/x');
    expect(resolveEvidencePreviewUrl('//cdn.example/x', '/prod-api')).toBe('//cdn.example/x');
    expect(resolveEvidencePreviewUrl('data:image/png;base64,AAAA', '/prod-api')).toBe('data:image/png;base64,AAAA');
  });

  it('相对 /resource/ 地址拼接到 API 网关基址而不是页面域名', () => {
    expect(resolveEvidencePreviewUrl('/resource/order-evidence/files/content?key=1', '/prod-api'))
      .toBe('/prod-api/resource/order-evidence/files/content?key=1');
    expect(resolveEvidencePreviewUrl('/resource/order-evidence/files/content?key=1', '/dev-api/'))
      .toBe('/dev-api/resource/order-evidence/files/content?key=1');
    expect(resolveEvidencePreviewUrl('/resource/order-evidence/files/content?key=1', 'https://gw.example/'))
      .toBe('https://gw.example/resource/order-evidence/files/content?key=1');
  });

  it('空值与其它路径不伪造地址', () => {
    expect(resolveEvidencePreviewUrl('', '/prod-api')).toBe('');
    expect(resolveEvidencePreviewUrl(null, '/prod-api')).toBe('');
    expect(resolveEvidencePreviewUrl('/resource/order-evidence/files/content?key=1', '')).toBe('/resource/order-evidence/files/content?key=1');
    expect(resolveEvidencePreviewUrl('/custom/path', '/prod-api')).toBe('/custom/path');
  });
});

describe('OrderEvidenceGallery 数据模型', () => {
  it('按证件照、活体、签名、车辆顺序分组并汇总可预览地址', () => {
    const categories = orderedCategories(catalog());
    expect(categories.map(item => item.category)).toEqual(['IDENTITY_DOCUMENT', 'LIVENESS', 'VEHICLE']);
    expect(availableAssets(catalog()).map(item => item.code)).toEqual(['INE_FRONT', 'STAMP']);
    expect(previewUrls(catalog())).toEqual([
      'https://gateway.example/resource/order-evidence/files/content?key=f',
      expect.stringMatching(/\/resource\/order-evidence\/files\/content\?key=s$/)
    ]);
    expect(assetPreviewUrl(categories[0].items[0])).toContain('/resource/order-evidence/files/content?key=f');
  });

  it('区分空态与不可用占位原因', () => {
    expect(isEmptyCatalog(null)).toBe(true);
    expect(isEmptyCatalog({ orderNo: 'ORDER-2', categories: [] })).toBe(true);
    expect(isEmptyCatalog({ orderNo: 'ORDER-2', categories: [{ category: 'VEHICLE', items: [{ category: 'VEHICLE', code: 'FRONT', state: 'UNAVAILABLE', unavailableReason: 'MISSING' }] }] })).toBe(false);
    expect(isEmptyCatalog(catalog())).toBe(false);
    const liveness = orderedCategories(catalog())[1].items[0];
    expect(assetDisplayState(liveness, {})).toBe('UNAVAILABLE');
    expect(assetUnavailableReason(liveness, {})).toBe('MOCK_PLACEHOLDER');
    expect(reasonLabelKey('MOCK_PLACEHOLDER')).toBe('storeWorkbench.evidenceGallery.reason.MOCK_PLACEHOLDER');
    expect(reasonLabelKey('UNKNOWN_CODE')).toBe('storeWorkbench.evidenceGallery.reason.UNKNOWN');
  });

  it('图片加载失败时回落为预览失败占位且不参与放大列表', () => {
    const front = orderedCategories(catalog())[0].items[0];
    expect(assetDisplayState(front, { INE_FRONT: true })).toBe('UNAVAILABLE');
    expect(assetUnavailableReason(front, { INE_FRONT: true })).toBe('PREVIEW_FAILED');
    const asset = { category: 'VEHICLE', code: 'VIN', state: 'UNAVAILABLE', unavailableReason: 'MISSING' };
    expect(assetDisplayState(asset, {})).toBe('UNAVAILABLE');
    expect(assetUnavailableReason(asset, {})).toBe('MISSING');
  });
});
