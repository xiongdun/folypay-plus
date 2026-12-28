import type { EvidenceDraft, EvidenceImageCode, EvidenceSaveCommand } from '@/store/api/types';

export const REQUIRED_EVIDENCE_IMAGES: EvidenceImageCode[] = ['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT'];

export function emptyEvidenceDraft(orderNo = ''): EvidenceDraft {
  return {
    orderNo,
    vin: '',
    images: {},
    emergencyContactName: '',
    emergencyContactPhone: '',
    emergencyContactRelationship: '',
    authorizationConfirmed: false,
    version: 0
  };
}

export function normalizeVin(vin: string): string {
  return vin.trim().toUpperCase();
}

export function isValidVin(vin: string): boolean {
  return /^[A-HJ-NPR-Z0-9]{17}$/.test(normalizeVin(vin));
}

export interface EvidenceRequirementOptions {
  requireVin?: boolean;
  requireEmergency?: boolean;
}

/** 默认只强制钢印与四向图片；VIN、紧急联系人与授权按场景可选（提车时由后端校验 VIN）。 */
export function evidenceMissingItems(draft: EvidenceDraft, options: EvidenceRequirementOptions = {}): string[] {
  const missing: string[] = [];
  if (options.requireVin && !isValidVin(draft.vin)) missing.push('VIN');
  if (!options.requireVin && draft.vin?.trim() && !isValidVin(draft.vin)) missing.push('VIN_INVALID');
  REQUIRED_EVIDENCE_IMAGES.forEach(code => {
    if (!draft.images[code]) missing.push(code);
  });
  if (options.requireEmergency) {
    if (!draft.emergencyContactName?.trim()) missing.push('EMERGENCY_NAME');
    if (!draft.emergencyContactPhone?.trim()) missing.push('EMERGENCY_PHONE');
  }
  return missing;
}

export function canDeliverEvidence(draft: EvidenceDraft, expectedVin?: string): boolean {
  return evidenceMissingItems(draft).length === 0 && (!expectedVin || normalizeVin(draft.vin) === normalizeVin(expectedVin));
}

/**
 * 恢复时只接受同一订单的草稿，空本地状态不得覆盖已有证据。
 * 服务端版本更高或显式刷新时采用服务端；同版本保留本地输入，避免切前后台/bfcache 丢失未保存内容。
 */
export function restoreEvidenceDraft(
  server: EvidenceDraft | null | undefined,
  local?: EvidenceDraft | null,
  options: { preferServer?: boolean } = {}
): EvidenceDraft | null {
  if (!server) return local?.orderNo && hasEvidenceContent(local) ? local : null;
  if (!local || local.orderNo !== server.orderNo) return server;
  if (options.preferServer) return server;
  if (!hasEvidenceContent(local)) return server;
  if (server.version > local.version) return server;
  return local;
}

export function hasEvidenceContent(draft: EvidenceDraft): boolean {
  return Boolean(
    draft.vin.trim() ||
      Object.values(draft.images).some(Boolean) ||
      draft.emergencyContactName?.trim() ||
      draft.emergencyContactPhone?.trim() ||
      draft.emergencyContactRelationship?.trim() ||
      draft.authorizationConfirmed
  );
}

export function applyEvidencePatch(
  current: EvidenceDraft,
  patch: Partial<Omit<EvidenceDraft, 'orderNo' | 'version'>> & { version: number },
  orderNo: string
): EvidenceDraft {
  if (current.orderNo !== orderNo || patch.version < current.version) return current;
  const patchContent: EvidenceDraft = { ...emptyEvidenceDraft(orderNo), ...patch, orderNo, version: patch.version };
  if (hasEvidenceContent(current) && !hasEvidenceContent(patchContent)) return current;
  const next: EvidenceDraft = {
    ...current,
    ...patch,
    orderNo,
    images: { ...current.images, ...patch.images },
    version: patch.version
  };
  return hasEvidenceContent(current) && !hasEvidenceContent(next) ? current : next;
}

export function normalizeEvidenceDraft(value: EvidenceDraft): EvidenceDraft {
  return {
    ...value,
    vin: value.vin || '',
    images: value.images || {},
    emergencyContactName: value.emergencyContactName || '',
    emergencyContactPhone: value.emergencyContactPhone || '',
    emergencyContactRelationship: value.emergencyContactRelationship || '',
    authorizationConfirmed: value.authorizationConfirmed === true,
    version: value.version || 0
  };
}

export function toEvidenceSaveCommand(draft: EvidenceDraft): EvidenceSaveCommand {
  return {
    orderNo: draft.orderNo,
    expectedVersion: draft.version,
    vin: normalizeVin(draft.vin),
    emergencyContactName: draft.emergencyContactName.trim(),
    emergencyContactPhone: draft.emergencyContactPhone.trim(),
    emergencyContactRelationship: draft.emergencyContactRelationship?.trim() || '',
    authorizationConfirmed: draft.authorizationConfirmed,
    images: draft.images
  };
}
