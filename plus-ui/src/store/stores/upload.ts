import { defineStore } from 'pinia';
import { computed, ref } from 'vue';
import { exchangeUploadTicket, getUploadEvidence, getUploadEvidenceFileUrl, saveUploadEvidence, uploadStoreEvidenceFile } from '@/store/api';
import type { EvidenceDraft, EvidenceImageCode, StoreEvidenceFile } from '@/store/api/types';
import { STORE_UPLOAD_SESSION_KEY } from '@/store/constants';
import { emptyEvidenceDraft, hasEvidenceContent, normalizeEvidenceDraft, restoreEvidenceDraft, toEvidenceSaveCommand } from '@/store/utils/evidence';
import { expiryEpoch } from '@/store/utils/ticket';
import { isUploadSessionInvalid } from '@/store/utils/errors';

interface StoredUploadSession {
  uploadSession: string;
  orderNo: string;
  expiresAt: string;
  expiresAtEpochMs?: number;
  /** 已兑换 ticket 仅用于识别刷新与重新扫码，不能再次兑换。 */
  sourceTicket?: string;
}

function readUploadSession(): StoredUploadSession | null {
  if (typeof sessionStorage === 'undefined') return null;
  try {
    const value = JSON.parse(sessionStorage.getItem(STORE_UPLOAD_SESSION_KEY) || 'null') as StoredUploadSession | null;
    const expires = expiryEpoch(value?.expiresAt, value?.expiresAtEpochMs);
    if (!value?.uploadSession || !value.orderNo || !Number.isFinite(expires) || expires <= Date.now()) return null;
    return value;
  } catch {
    return null;
  }
}

function errorStatus(error: unknown): number | undefined {
  const value = error as { status?: number; response?: { status?: number } };
  return value?.status ?? value?.response?.status;
}

export const useStoreUpload = defineStore('store-public-upload', () => {
  const stored = readUploadSession();
  const uploadSession = ref(stored?.uploadSession || '');
  const orderNo = ref(stored?.orderNo || '');
  const expiresAt = ref(stored?.expiresAt || '');
  const expiresAtEpochMs = ref(stored ? expiryEpoch(stored.expiresAt, stored.expiresAtEpochMs) : Number.NaN);
  const sourceTicket = ref(stored?.sourceTicket || '');
  const draft = ref<EvidenceDraft>(emptyEvidenceDraft(stored?.orderNo || ''));
  const imageUrls = ref<Partial<Record<EvidenceImageCode, string>>>({});
  const busy = ref(false);
  const errorCode = ref('');
  const ready = computed(() => Boolean(uploadSession.value && orderNo.value && Number.isFinite(expiresAtEpochMs.value) && expiresAtEpochMs.value > Date.now()));

  function clear(): void {
    uploadSession.value = '';
    orderNo.value = '';
    expiresAt.value = '';
    expiresAtEpochMs.value = Number.NaN;
    sourceTicket.value = '';
    draft.value = emptyEvidenceDraft();
    imageUrls.value = {};
    errorCode.value = '';
    if (typeof sessionStorage !== 'undefined') sessionStorage.removeItem(STORE_UPLOAD_SESSION_KEY);
  }

  function fail(code: string): false {
    if (['EXPIRED', 'UNAUTHORIZED', 'FORBIDDEN', 'TICKET_USED', 'TICKET_REVOKED', 'TICKET_EXPIRED'].includes(code)) clear();
    errorCode.value = code;
    return false;
  }

  function expire(): void {
    clear();
    errorCode.value = 'EXPIRED';
  }

  async function refreshImageUrls(): Promise<void> {
    const entries = Object.entries(draft.value.images).filter((entry): entry is [EvidenceImageCode, string] => Boolean(entry[1]));
    const results = await Promise.all(entries.map(async ([code, resourceRef]) => {
      try {
        return [code, (await getUploadEvidenceFileUrl(uploadSession.value, orderNo.value, resourceRef)).data] as const;
      } catch {
        return [code, ''] as const;
      }
    }));
    imageUrls.value = Object.fromEntries(results.filter(([, url]) => Boolean(url)));
  }

  async function exchange(ticket: string): Promise<boolean> {
    if (!ticket.trim() || busy.value) return false;
    busy.value = true;
    errorCode.value = '';
    try {
      const response = await exchangeUploadTicket(ticket.trim());
      const session = response.data;
      const expires = expiryEpoch(session.expiresAt, session.expiresAtEpochMs);
      if (!session.uploadSession || !session.orderNo || session.evidence?.orderNo !== session.orderNo
        || !Number.isFinite(expires) || expires <= Date.now()) return fail('INVALID_SESSION');
      uploadSession.value = session.uploadSession;
      orderNo.value = session.orderNo;
      expiresAt.value = session.expiresAt;
      expiresAtEpochMs.value = expires;
      sourceTicket.value = ticket.trim();
      const serverDraft = normalizeEvidenceDraft(session.evidence);
      // 重新扫码兑换新短会时以服务端草稿为准，不把上一短会的本地状态带过去。
      draft.value = restoreEvidenceDraft(serverDraft, draft.value, { preferServer: true }) || serverDraft;
      if (typeof sessionStorage !== 'undefined') {
        const value: StoredUploadSession = {
          uploadSession: uploadSession.value,
          orderNo: orderNo.value,
          expiresAt: expiresAt.value,
          expiresAtEpochMs: expiresAtEpochMs.value,
          sourceTicket: sourceTicket.value
        };
        sessionStorage.setItem(STORE_UPLOAD_SESSION_KEY, JSON.stringify(value));
      }
      await refreshImageUrls();
      return true;
    } catch {
      clear();
      return fail('TICKET_REJECTED');
    } finally {
      busy.value = false;
    }
  }

  async function restore(preferServer = false): Promise<boolean> {
    if (!ready.value || busy.value) return false;
    busy.value = true;
    errorCode.value = '';
    try {
      const response = await getUploadEvidence(uploadSession.value, orderNo.value);
      if (response.data.orderNo !== orderNo.value) return fail('FORBIDDEN');
      const local = draft.value;
      const serverDraft = normalizeEvidenceDraft(response.data);
      draft.value = restoreEvidenceDraft(serverDraft, local, { preferServer }) || serverDraft;
      await refreshImageUrls();
      return true;
    } catch (error) {
      if (isUploadSessionInvalid(error)) return fail('EXPIRED');
      const status = errorStatus(error);
      return fail(status === 401 ? 'EXPIRED' : status === 403 ? 'FORBIDDEN' : 'RESTORE_FAILED');
    } finally {
      busy.value = false;
    }
  }

  async function save(): Promise<boolean> {
    if (!ready.value || busy.value || draft.value.orderNo !== orderNo.value) return false;
    if (!hasEvidenceContent(draft.value)) {
      errorCode.value = 'EMPTY_DRAFT';
      return false;
    }
    busy.value = true;
    errorCode.value = '';
    try {
      const response = await saveUploadEvidence(uploadSession.value, toEvidenceSaveCommand(draft.value));
      if (response.data.orderNo !== orderNo.value) return fail('FORBIDDEN');
      const serverDraft = normalizeEvidenceDraft(response.data);
      draft.value = restoreEvidenceDraft(serverDraft, draft.value) || serverDraft;
      return true;
    } catch (error) {
      // 重新出码/撤销会吊销手机短会；后台业务失败目前是 code 500，需要按业务消息清理并提示重新扫码。
      if (isUploadSessionInvalid(error)) return fail('EXPIRED');
      const status = errorStatus(error);
      return fail(status === 401 ? 'EXPIRED' : status === 403 ? 'FORBIDDEN' : 'SAVE_FAILED');
    } finally {
      busy.value = false;
    }
  }

  async function uploadImage(file: File, code: EvidenceImageCode): Promise<StoreEvidenceFile | null> {
    if (!ready.value || busy.value) return null;
    busy.value = true;
    errorCode.value = '';
    try {
      const response = await uploadStoreEvidenceFile(uploadSession.value, file, code, orderNo.value);
      const image = response.data;
      if (!image.resourceRef || image.evidenceType !== code || !image.resourceRef.startsWith(`oss://store/evidence/${orderNo.value}/`)) {
        errorCode.value = 'UPLOAD_FAILED';
        return null;
      }
      draft.value.images = { ...draft.value.images, [code]: image.resourceRef };
      return image;
    } catch (error) {
      if (isUploadSessionInvalid(error)) {
        fail('EXPIRED');
        return null;
      }
      const status = errorStatus(error);
      if (status === 401 || status === 403) {
        fail(status === 401 ? 'EXPIRED' : 'FORBIDDEN');
        return null;
      }
      errorCode.value = 'UPLOAD_FAILED';
      return null;
    } finally {
      busy.value = false;
    }
  }

  return { uploadSession, orderNo, expiresAt, expiresAtEpochMs, sourceTicket, draft, imageUrls, busy, ready, errorCode, exchange, restore, save, uploadImage, clear, expire };
});
