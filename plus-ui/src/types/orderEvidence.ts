export type OrderEvidenceCategoryCode = 'IDENTITY_DOCUMENT' | 'LIVENESS' | 'SIGNATURE' | 'VEHICLE';

export type OrderEvidenceAssetCode =
  | 'INE_FRONT'
  | 'INE_BACK'
  | 'LIVENESS'
  | 'FACE_MATCH'
  | 'SIGNATURE'
  | 'VIN'
  | 'STAMP'
  | 'FRONT'
  | 'REAR'
  | 'LEFT'
  | 'RIGHT';

export type OrderEvidenceAssetState = 'AVAILABLE' | 'UNAVAILABLE';

export type OrderEvidenceUnavailableReason = 'MISSING' | 'MOCK_PLACEHOLDER' | 'UNSUPPORTED' | 'PREVIEW_FAILED';

/** 镜像后端 OrderEvidenceAssetVo，只含可用状态与短期预览地址。 */
export interface OrderEvidenceAsset {
  category: OrderEvidenceCategoryCode | string;
  code: OrderEvidenceAssetCode | string;
  state: OrderEvidenceAssetState | string;
  unavailableReason?: OrderEvidenceUnavailableReason | string | null;
  previewUrl?: string | null;
  capturedAt?: string | null;
}

export interface OrderEvidenceCategory {
  category: OrderEvidenceCategoryCode | string;
  items: OrderEvidenceAsset[];
}

export interface OrderEvidenceCatalog {
  orderNo: string;
  categories: OrderEvidenceCategory[];
}
