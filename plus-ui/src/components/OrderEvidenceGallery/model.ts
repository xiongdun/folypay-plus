import type { OrderEvidenceAsset, OrderEvidenceCatalog, OrderEvidenceCategory } from '@/types/orderEvidence';
import { resolveEvidencePreviewUrl } from '@/utils/orderEvidence';

export const EVIDENCE_CATEGORY_ORDER = ['IDENTITY_DOCUMENT', 'LIVENESS', 'SIGNATURE', 'VEHICLE'] as const;

export const EVIDENCE_CATEGORY_LABEL_KEYS: Record<string, string> = {
  IDENTITY_DOCUMENT: 'storeWorkbench.evidenceGallery.category.IDENTITY_DOCUMENT',
  LIVENESS: 'storeWorkbench.evidenceGallery.category.LIVENESS',
  SIGNATURE: 'storeWorkbench.evidenceGallery.category.SIGNATURE',
  VEHICLE: 'storeWorkbench.evidenceGallery.category.VEHICLE'
};

export const EVIDENCE_ASSET_LABEL_KEYS: Record<string, string> = {
  INE_FRONT: 'storeWorkbench.evidenceGallery.asset.INE_FRONT',
  INE_BACK: 'storeWorkbench.evidenceGallery.asset.INE_BACK',
  LIVENESS: 'storeWorkbench.evidenceGallery.asset.LIVENESS',
  FACE_MATCH: 'storeWorkbench.evidenceGallery.asset.FACE_MATCH',
  SIGNATURE: 'storeWorkbench.evidenceGallery.asset.SIGNATURE',
  VIN: 'storeWorkbench.evidenceGallery.asset.VIN',
  STAMP: 'storeWorkbench.evidenceGallery.asset.STAMP',
  FRONT: 'storeWorkbench.evidenceGallery.asset.FRONT',
  REAR: 'storeWorkbench.evidenceGallery.asset.REAR',
  LEFT: 'storeWorkbench.evidenceGallery.asset.LEFT',
  RIGHT: 'storeWorkbench.evidenceGallery.asset.RIGHT'
};

export const EVIDENCE_REASON_LABEL_KEYS: Record<string, string> = {
  MISSING: 'storeWorkbench.evidenceGallery.reason.MISSING',
  MOCK_PLACEHOLDER: 'storeWorkbench.evidenceGallery.reason.MOCK_PLACEHOLDER',
  UNSUPPORTED: 'storeWorkbench.evidenceGallery.reason.UNSUPPORTED',
  PREVIEW_FAILED: 'storeWorkbench.evidenceGallery.reason.PREVIEW_FAILED'
};

export function categoryLabelKey(category?: string | null): string {
  return (category && EVIDENCE_CATEGORY_LABEL_KEYS[category]) || 'storeWorkbench.evidenceGallery.category.UNKNOWN';
}

export function assetLabelKey(code?: string | null): string {
  return (code && EVIDENCE_ASSET_LABEL_KEYS[code]) || 'storeWorkbench.evidenceGallery.asset.UNKNOWN';
}

export function reasonLabelKey(reason?: string | null): string {
  return (reason && EVIDENCE_REASON_LABEL_KEYS[reason]) || 'storeWorkbench.evidenceGallery.reason.UNKNOWN';
}

/** 分类按证件照、活体、签名、车辆顺序输出，未知分类排后，空目录返回空数组（界面显示空态）。 */
export function orderedCategories(catalog?: OrderEvidenceCatalog | null): OrderEvidenceCategory[] {
  const source = (catalog?.categories || []).filter(item => item && Array.isArray(item.items));
  const rank = (category: string) => {
    const index = (EVIDENCE_CATEGORY_ORDER as readonly string[]).indexOf(category);
    return index === -1 ? EVIDENCE_CATEGORY_ORDER.length : index;
  };
  return [...source].toSorted((left, right) => rank(left.category) - rank(right.category));
}

export function availableAssets(catalog?: OrderEvidenceCatalog | null): OrderEvidenceAsset[] {
  return orderedCategories(catalog).flatMap(category => category.items).filter(item => item.state === 'AVAILABLE' && Boolean(item.previewUrl));
}

/** 所有可预览影像的放大列表，相对地址已拼接到 API 网关基址。 */
export function previewUrls(catalog?: OrderEvidenceCatalog | null): string[] {
  return availableAssets(catalog).map(item => resolveEvidencePreviewUrl(item.previewUrl));
}

export function assetDisplayState(asset: OrderEvidenceAsset, failedCodes: Record<string, boolean>): 'AVAILABLE' | 'UNAVAILABLE' {
  if (asset.state !== 'AVAILABLE' || !asset.previewUrl) return 'UNAVAILABLE';
  if (failedCodes[asset.code]) return 'UNAVAILABLE';
  return 'AVAILABLE';
}

export function assetUnavailableReason(asset: OrderEvidenceAsset, failedCodes: Record<string, boolean>): string {
  if (asset.state === 'AVAILABLE' && asset.previewUrl && failedCodes[asset.code]) return 'PREVIEW_FAILED';
  return asset.unavailableReason || 'MISSING';
}

export function assetPreviewUrl(asset: OrderEvidenceAsset): string {
  return resolveEvidencePreviewUrl(asset.previewUrl);
}

export function isEmptyCatalog(catalog?: OrderEvidenceCatalog | null): boolean {
  return availableAssets(catalog).length === 0 && orderedCategories(catalog).every(category => category.items.length === 0);
}
