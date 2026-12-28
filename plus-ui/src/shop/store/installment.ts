import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import router from '@/router';
import { removeShopToken } from '@/shop/utils/auth';
import { SHOP_LOGIN_PATH } from '@/shop/router';
import { useShopStore } from '@/shop/store/shop';
import * as api from '@/shop/installment/api';
import { isDraftConflict, isPlanExpired, readInstallmentError } from '@/shop/installment/errors';
import { applyDraftSection, buildSubmitPayload, createEmptyApplication, serializeDraftSection } from '@/shop/installment/model';
import { canEditApplication, isJourneyPolling, safeShopRedirect, shouldApplyProjection } from '@/shop/installment/routing';
import {
  isPaymentFinalSuccess,
  isPaymentPolling,
  isPaymentRecoverable,
  isVerificationSuccess,
  safeControlledUrl
} from '@/shop/installment/presentation';
import type {
  ConfirmPlanCommand,
  InstallmentActionReceipt,
  InstallmentApplicationData,
  InstallmentDocument,
  InstallmentDraftSection,
  InstallmentFileReceipt,
  InstallmentJourney,
  InstallmentPayment,
  InstallmentPaymentType,
  InstallmentRepayPlan,
  InstallmentContractContent,
  InstallmentSubmissionReceipt,
  InstallmentSupplement,
  InstallmentVerification,
  SignContractCommand,
  ReviseContractCommand,
  SubmitSupplementCommand,
  VerificationCommand,
  VerificationType
} from '@/shop/installment/types';
import { clearInstallmentUi, readInstallmentUi, writeInstallmentUi } from '@/shop/installment/uiStorage';
import { firstErrorField, hasSectionContent, invalidateOcrForDocumentReplacement, validateInstallmentApplication } from '@/shop/installment/validation';
import type { InstallmentFieldErrors } from '@/shop/installment/validation';
import { createRequestId } from '@/utils/crypto';
import { collectShopDeviceInfo } from '@/shop/utils/deviceSignals';
import { createBehaviorTracker, type BehaviorTracker } from '@/shop/utils/behaviorTracker';

const SECTIONS: InstallmentDraftSection[] = ['PERSONAL', 'ADDRESS', 'EMPLOYMENT', 'CONTACTS', 'BANK', 'DOCUMENTS', 'CONSENTS'];
const MAX_POLL_ATTEMPTS = 20;
const POLL_INTERVAL_MS = 3000;
const MAX_PAYMENT_POLL_ATTEMPTS = 20;
const PAYMENT_POLL_INTERVAL_MS = 3000;
const PAYMENT_CHANNELS = ['SPEI', 'OXXO', 'CARD', 'PAY_PAGE'];
const PAYMENT_NO_PATTERN = /^[A-Za-z0-9_.:-]{1,64}$/;

function requestId(prefix: string): string {
  return createRequestId(prefix);
}

export interface IdentityEvidence {
  evidenceResourceRef?: string;
  evidenceSha256?: string;
  documentHash?: string;
}

export interface RepaymentInput {
  amount: number | string;
  channel: string;
  periodNo?: number;
  billNo?: string;
  repayApplyId?: number;
  earlySettlement?: boolean;
}

export const useInstallmentStore = defineStore('shop-installment', () => {
  const shop = useShopStore();
  const orderNo = ref('');
  const journey = ref<InstallmentJourney>();
  const application = ref<InstallmentApplicationData>(createEmptyApplication(shop.apiLang()));
  const draftVersions = ref<Partial<Record<InstallmentDraftSection, number>>>({});
  const activeSection = ref<InstallmentDraftSection>('PERSONAL');
  const fieldErrors = ref<InstallmentFieldErrors>({});
  const loading = ref(false);
  const saving = ref(false);
  const submitting = ref(false);
  const acting = ref(false);
  const uploading = ref(false);
  const polling = ref(false);
  const pollingExhausted = ref(false);
  const draftConflict = ref(false);
  const planExpired = ref(false);
  const errorCode = ref('');
  const lastErrorField = ref('');
  const lastActionReceipt = ref<InstallmentActionReceipt>();
  const lastSubmission = ref<InstallmentSubmissionReceipt>();
  const repaymentPlan = ref<InstallmentRepayPlan>();
  const supplementRequestIds = ref<Record<string, string>>({});
  const payments = ref<InstallmentPayment[]>([]);
  const paymentsLoaded = ref(false);
  const paymentsStale = ref(false);
  const paymentLoading = ref(false);
  const paymentActing = ref(false);
  const paymentPolling = ref(false);
  const paymentPollingExhausted = ref(false);

  let generation = 0;
  let querySequence = 0;
  let draftSequence = 0;
  let paymentQuerySequence = 0;
  let pollTimer: ReturnType<typeof setTimeout> | undefined;
  let paymentPollTimer: ReturnType<typeof setTimeout> | undefined;
  let submitPromise: Promise<boolean> | undefined;
  let applicationRequestId = '';
  let planRequestId = '';
  let signRequestId = '';
  let revisionRequestId = '';
  const verificationRequestIds: Partial<Record<VerificationType, string>> = {};
  const verificationActionUrls: Record<string, string> = {};
  const consentRevokeRequestIds: Record<string, string> = {};
  let behaviorTracker: BehaviorTracker | undefined;
  let behaviorTrackerOrder = '';
  let downPaymentRequest: { signature: string; requestId: string } | undefined;
  let repaymentRequest: { signature: string; requestId: string } | undefined;

  const editable = computed(() => canEditApplication(journey.value));
  const signed = computed(() => ['SIGNED', 'COMPLETED'].includes(journey.value?.contractStatus || ''));

  function stopPolling() {
    if (pollTimer !== undefined) clearTimeout(pollTimer);
    pollTimer = undefined;
    polling.value = false;
  }

  function stopPaymentPolling() {
    if (paymentPollTimer !== undefined) clearTimeout(paymentPollTimer);
    paymentPollTimer = undefined;
    paymentPolling.value = false;
  }

  function resetPaymentState() {
    stopPaymentPolling();
    paymentQuerySequence += 1;
    payments.value = [];
    paymentsLoaded.value = false;
    paymentsStale.value = false;
    paymentLoading.value = false;
    paymentActing.value = false;
    paymentPollingExhausted.value = false;
    downPaymentRequest = undefined;
    repaymentRequest = undefined;
  }

  function clearSensitiveState() {
    stopPolling();
    resetPaymentState();
    journey.value = undefined;
    application.value = createEmptyApplication(shop.apiLang());
    draftVersions.value = {};
    fieldErrors.value = {};
    draftConflict.value = false;
    planExpired.value = false;
    pollingExhausted.value = false;
    lastActionReceipt.value = undefined;
    lastSubmission.value = undefined;
    repaymentPlan.value = undefined;
    supplementRequestIds.value = {};
    applicationRequestId = '';
    planRequestId = '';
    signRequestId = '';
    revisionRequestId = '';
    for (const key of Object.keys(verificationRequestIds) as VerificationType[]) delete verificationRequestIds[key];
    for (const key of Object.keys(verificationActionUrls)) delete verificationActionUrls[key];
    for (const key of Object.keys(consentRevokeRequestIds)) delete consentRevokeRequestIds[key];
    behaviorTracker = undefined;
    behaviorTrackerOrder = '';
  }

  function startBehaviorTracking() {
    if (!orderNo.value) return;
    if (behaviorTracker && behaviorTrackerOrder === orderNo.value) return;
    behaviorTrackerOrder = orderNo.value;
    behaviorTracker = createBehaviorTracker({
      pageCode: 'installment_form',
      deviceId: collectShopDeviceInfo().deviceId
    });
  }

  function trackBehaviorFieldChange(fieldCode: string) {
    if (!behaviorTracker || behaviorTrackerOrder !== orderNo.value) return;
    behaviorTracker.recordFieldChange(fieldCode);
  }

  function trackBehaviorCopyPaste() {
    if (!behaviorTracker || behaviorTrackerOrder !== orderNo.value) return;
    behaviorTracker.recordCopyPaste();
  }

  async function uploadBehaviorEvents(currentOrder: string, currentGeneration: number) {
    if (!behaviorTracker || behaviorTrackerOrder !== currentOrder) return;
    const hasConsent = application.value.consents.some(item => item.consentType === 'BEHAVIOR_EVENT'
      && item.noticeVersion && item.consentTime && item.consentMethod);
    if (!hasConsent) return;
    try {
      const batch = behaviorTracker.takeBatch();
      if (!batch.events.length || currentOrder !== orderNo.value || currentGeneration !== generation) return;
      if (typeof api.reportInstallmentBehaviorEvents !== 'function') return;
      await api.reportInstallmentBehaviorEvents(currentOrder, {
        ...batch,
        ...(application.value.device?.deviceId ? { deviceId: application.value.device.deviceId } : {})
      });
    } catch {
      // 采集关闭、授权缺失或网络异常时静默降级，不伪造成功也不阻断正式提交。
    }
  }

  function handleSessionExpired(error: unknown): boolean {
    if (readInstallmentError(error).status !== 401) return false;
    const redirect = safeShopRedirect(router.currentRoute.value.fullPath);
    clearSensitiveState();
    orderNo.value = '';
    removeShopToken();
    router.replace({ path: SHOP_LOGIN_PATH, query: { redirect: encodeURIComponent(redirect) } });
    return true;
  }

  function captureError(error: unknown) {
    if (handleSessionExpired(error)) return;
    const info = readInstallmentError(error);
    errorCode.value = info.code || 'REQUEST_FAILED';
    if (Object.keys(info.fieldErrors).length) {
      fieldErrors.value = { ...fieldErrors.value, ...info.fieldErrors };
      lastErrorField.value = firstErrorField(info.fieldErrors) || '';
    }
  }

  function activate(value: string) {
    if (!value || orderNo.value === value) return;
    const previous = orderNo.value;
    generation += 1;
    querySequence += 1;
    draftSequence += 1;
    clearSensitiveState();
    if (previous) clearInstallmentUi(previous);
    orderNo.value = value;
    errorCode.value = '';
    activeSection.value = readInstallmentUi(value).section;
  }

  function applyProjection(next: InstallmentJourney): boolean {
    if (next.mallOrderNo !== orderNo.value || !shouldApplyProjection(journey.value, next)) return false;
    journey.value = next;
    planExpired.value = false;
    if (!canEditApplication(next)) {
      fieldErrors.value = {};
      draftConflict.value = false;
    }
    return true;
  }

  async function loadDrafts(targetGeneration = generation) {
    const currentOrder = orderNo.value;
    const sequence = ++draftSequence;
    const response = await api.getInstallmentDrafts(currentOrder);
    if (currentOrder !== orderNo.value || targetGeneration !== generation || sequence !== draftSequence) return;
    let restored = createEmptyApplication(shop.apiLang());
    const versions: Partial<Record<InstallmentDraftSection, number>> = {};
    for (const draft of response.data || []) {
      if (!SECTIONS.includes(draft.section)) continue;
      restored = applyDraftSection(restored, draft.section, draft.content);
      versions[draft.section] = draft.version;
    }
    application.value = restored;
    draftVersions.value = versions;
    draftConflict.value = false;
  }

  async function refresh(options: { drafts?: boolean; background?: boolean } = {}) {
    if (!orderNo.value) return false;
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    const sequence = ++querySequence;
    if (!options.background) loading.value = true;
    errorCode.value = '';
    try {
      const response = await api.getInstallmentJourney(currentOrder);
      if (!response.data || currentOrder !== orderNo.value || currentGeneration !== generation || sequence !== querySequence) return false;
      if (!applyProjection(response.data)) return false;
      if (options.drafts !== false && canEditApplication(response.data)) await loadDrafts(currentGeneration);
      return true;
    } catch (error) {
      if (currentOrder === orderNo.value && currentGeneration === generation) captureError(error);
      return false;
    } finally {
      if (currentOrder === orderNo.value && currentGeneration === generation && sequence === querySequence) loading.value = false;
    }
  }

  async function load() {
    const loaded = await refresh({ drafts: true });
    if (loaded && journey.value && isJourneyPolling(journey.value)) startPolling();
    return loaded;
  }

  function setActiveSection(section: InstallmentDraftSection) {
    if (!SECTIONS.includes(section) || !orderNo.value) return;
    activeSection.value = section;
    writeInstallmentUi(orderNo.value, { section });
  }

  async function saveSection(section = activeSection.value, allowEmpty = false): Promise<boolean> {
    if (!editable.value || !orderNo.value || saving.value) return false;
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    const version = draftVersions.value[section] ?? 0;
    if (!allowEmpty && version > 0 && !hasSectionContent(application.value, section)) {
      errorCode.value = 'EMPTY_DRAFT';
      return false;
    }
    saving.value = true;
    errorCode.value = '';
    try {
      const response = await api.saveInstallmentDraft(currentOrder, section, { content: serializeDraftSection(application.value, section), version });
      if (!response.data || currentOrder !== orderNo.value || currentGeneration !== generation || response.data.readOnly) return false;
      draftVersions.value[section] = response.data.version;
      draftConflict.value = false;
      return true;
    } catch (error) {
      if (isDraftConflict(error)) draftConflict.value = true;
      captureError(error);
      return false;
    } finally {
      if (currentOrder === orderNo.value && currentGeneration === generation) saving.value = false;
    }
  }

  async function recoverDraft() {
    draftSequence += 1;
    await loadDrafts(generation);
  }

  async function saveAllSections(): Promise<boolean> {
    for (const section of SECTIONS) {
      if ((draftVersions.value[section] ?? 0) === 0 && !hasSectionContent(application.value, section)) continue;
      if (!(await saveSection(section))) return false;
    }
    return true;
  }

  async function submitApplication(): Promise<boolean> {
    if (submitPromise) return submitPromise;
    if (!editable.value || !orderNo.value) return false;
    const errors = validateInstallmentApplication(application.value);
    fieldErrors.value = errors;
    lastErrorField.value = firstErrorField(errors) || '';
    if (Object.keys(errors).length) {
      errorCode.value = 'VALIDATION_FAILED';
      return false;
    }
    submitting.value = true;
    applicationRequestId ||= requestId('profile');
    submitPromise = (async () => {
      const currentOrder = orderNo.value;
      const currentGeneration = generation;
      try {
        application.value.device = collectShopDeviceInfo();
        if (!(await saveAllSections())) return false;
        try {
          if (typeof api.reportInstallmentDevice === 'function') {
            await api.reportInstallmentDevice(currentOrder, { device: application.value.device });
          }
        } catch {
          // 设备服务未开启或网络异常不阻断正式进件；设备信号仍随提交载荷保存。
        }
        const response = await api.submitInstallmentApplication(currentOrder, {
          requestId: applicationRequestId,
          application: buildSubmitPayload(application.value, applicationRequestId)
        });
        const receipt = response.data;
        if (!receipt || receipt.mallOrderNo !== currentOrder || receipt.requestId !== applicationRequestId
          || (journey.value?.creditApplyNo && receipt.creditApplyNo !== journey.value.creditApplyNo)) {
          errorCode.value = 'OWNERSHIP_CONFLICT';
          return false;
        }
        if (currentOrder !== orderNo.value || currentGeneration !== generation) return false;
        if (receipt.status !== 'REJECTED') await uploadBehaviorEvents(currentOrder, currentGeneration);
        lastSubmission.value = receipt;
        await refresh({ drafts: false, background: true });
        if (journey.value && isJourneyPolling(journey.value)) startPolling();
        return receipt.status !== 'REJECTED';
      } catch (error) {
        captureError(error);
        return false;
      } finally {
        submitting.value = false;
        submitPromise = undefined;
      }
    })();
    return submitPromise;
  }

  function updateDocument(document: InstallmentDocument) {
    if (!editable.value || !/^oss:\/\/credit\/identity\/[A-Za-z0-9/_\-.]+$/.test(document.fileUrl) || document.fileUrl.includes('..')) return false;
    application.value.documents = [...application.value.documents.filter(item => item.docType !== document.docType), document];
    if ((document.docType === 'INE_FRONT' || document.docType === 'INE_BACK') && journey.value) {
      journey.value.verifications = invalidateOcrForDocumentReplacement(journey.value.verifications);
      delete verificationRequestIds.OCR;
    }
    return true;
  }

  async function uploadEvidence(file: File, evidenceType: InstallmentFileReceipt['evidenceType'], documentHash?: string): Promise<InstallmentFileReceipt | undefined> {
    const response = await api.uploadInstallmentFile(file, orderNo.value, evidenceType, documentHash);
    const receipt = response.data;
    const supplementTypes = ['INCOME_DOCUMENT', 'IDENTITY_DOCUMENT', 'ADDRESS_DOCUMENT', 'EMPLOYMENT_DOCUMENT', 'OTHER_SUPPLEMENT'];
    const prefix = evidenceType === 'SIGNATURE' ? 'oss://credit/contract/' : supplementTypes.includes(evidenceType) ? 'oss://credit/supplement/' : 'oss://credit/identity/';
    if (!receipt || !receipt.evidenceResourceRef.startsWith(prefix) || !/^oss:\/\/credit\/(identity|contract|supplement)\/[A-Za-z0-9/_\-.]+$/.test(receipt.evidenceResourceRef)
      || receipt.evidenceResourceRef.includes('..') || !/^[0-9a-f]{64}$/i.test(receipt.evidenceSha256) || !/^[0-9a-f]{64}$/i.test(receipt.documentHash)) {
      errorCode.value = 'UPLOAD_FAILED';
      return undefined;
    }
    return receipt;
  }

  async function uploadDocument(file: File, docType: InstallmentDocument['docType']): Promise<boolean> {
    if (!editable.value || uploading.value) return false;
    const evidenceType = docType === 'INE_FRONT' ? 'DOCUMENT_FRONT' : docType === 'INE_BACK' ? 'DOCUMENT_BACK' : undefined;
    if (!evidenceType) {
      errorCode.value = 'IMAGE_TYPE';
      return false;
    }
    uploading.value = true;
    errorCode.value = '';
    try {
      const receipt = await uploadEvidence(file, evidenceType);
      if (!receipt) return false;
      return updateDocument({ docType, fileUrl: receipt.evidenceResourceRef, evidenceSha256: receipt.evidenceSha256, documentHash: receipt.documentHash });
    } catch (error) {
      captureError(error);
      return false;
    } finally {
      uploading.value = false;
    }
  }

  async function uploadSignature(file: File): Promise<InstallmentFileReceipt | undefined> {
    if (uploading.value || !journey.value?.allowedActions.includes('SIGN_CONTRACT')) return undefined;
    uploading.value = true;
    errorCode.value = '';
    try {
      return await uploadEvidence(file, 'SIGNATURE');
    } catch (error) {
      captureError(error);
      return undefined;
    } finally {
      uploading.value = false;
    }
  }

  async function grantConsent(consentType: string, noticeVersion: string): Promise<boolean> {
    if (!editable.value) return false;
    const consentTime = new Date().toISOString();
    const consent = {
      consentType,
      noticeVersion,
      consentMethod: 'EXPRESS' as const,
      consentTime,
      evidence: `web-checkbox:${noticeVersion}:${consentTime}`
    };
    application.value.consents = [...application.value.consents.filter(item => item.consentType !== consentType), consent];
    return saveSection('CONSENTS');
  }

  async function revokeConsent(consentType: string): Promise<boolean> {
    stopPolling();
    if (editable.value) {
      application.value.consents = application.value.consents.filter(item => item.consentType !== consentType);
      return saveSection('CONSENTS', true);
    }
    if (!journey.value?.allowedActions.includes('REVOKE_CONSENT')) {
      errorCode.value = 'CONSENT_REVOKE_UNAVAILABLE';
      return false;
    }
    const id = (consentRevokeRequestIds[consentType] ||= requestId('consent'));
    const succeeded = await runReceiptAction(id, () => api.revokeInstallmentConsent(orderNo.value, { requestId: id, consentType }));
    if (succeeded) application.value.consents = application.value.consents.filter(item => item.consentType !== consentType);
    return succeeded;
  }

  function upsertVerification(next: InstallmentVerification): boolean {
    if (!journey.value || next.mallOrderNo !== orderNo.value) return false;
    if (journey.value.creditApplyNo && next.creditApplyNo !== journey.value.creditApplyNo) return false;
    const current = journey.value.verifications.find(item => item.verificationRequestId === next.verificationRequestId);
    if (current?.version !== undefined && next.version !== undefined && next.version < current.version) return false;
    journey.value.verifications = [...journey.value.verifications.filter(item => item.verificationRequestId !== next.verificationRequestId), next];
    return true;
  }

  async function startVerification(verificationType: VerificationType, evidence: IdentityEvidence = {}): Promise<boolean> {
    const allowed = journey.value?.allowedActions.includes('START_IDENTITY') || journey.value?.allowedActions.includes('SUBMIT_SUPPLEMENT');
    if (!allowed || acting.value) return false;
    const document = verificationType === 'OCR' ? application.value.documents.find(item => item.docType === 'INE_FRONT') : undefined;
    const liveness = journey.value?.verifications.find(item => item.verificationType === 'LIVENESS' && isVerificationSuccess(item));
    const effectiveEvidence: IdentityEvidence = verificationType === 'LIVENESS' ? {} : {
      evidenceResourceRef: evidence.evidenceResourceRef
        || (verificationType === 'OCR' ? document?.fileUrl : liveness?.captureResourceRef),
      evidenceSha256: evidence.evidenceSha256
        || (verificationType === 'OCR' ? document?.evidenceSha256 : liveness?.captureSha256),
      documentHash: evidence.documentHash
        || document?.documentHash
    };
    if ((verificationType === 'OCR' && (!effectiveEvidence.evidenceResourceRef || !effectiveEvidence.evidenceSha256 || !effectiveEvidence.documentHash))
      || (verificationType === 'FACE_MATCH' && (!effectiveEvidence.evidenceResourceRef || !effectiveEvidence.evidenceSha256))) {
      errorCode.value = 'IDENTITY_EVIDENCE_REQUIRED';
      return false;
    }
    const previous = journey.value.verifications.find(item => item.verificationType === verificationType)?.status;
    if (previous && ['REJECT', 'TECHNICAL_FAILURE', 'EXPIRED'].includes(previous)) delete verificationRequestIds[verificationType];
    const verificationRequestId = (verificationRequestIds[verificationType] ||= requestId('verify'));
    const command: VerificationCommand = { verificationType, verificationRequestId, ...effectiveEvidence };
    return runIdentityAction(() => api.startInstallmentIdentity(orderNo.value, command));
  }

  async function recoverVerification(verificationRequestId: string): Promise<boolean> {
    if (!journey.value?.allowedActions.includes('RECOVER_IDENTITY') || acting.value) return false;
    return runIdentityAction(() => api.recoverInstallmentIdentity(orderNo.value, verificationRequestId));
  }

  async function runIdentityAction(action: () => Promise<{ data?: InstallmentVerification }>): Promise<boolean> {
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    acting.value = true;
    errorCode.value = '';
    try {
      const response = await action();
      if (!response.data || currentOrder !== orderNo.value || currentGeneration !== generation) return false;
      if (response.data.actionUrl) verificationActionUrls[response.data.verificationRequestId] = response.data.actionUrl;
      const applied = upsertVerification(response.data);
      await refresh({ drafts: false, background: true });
      if (journey.value && isJourneyPolling(journey.value)) startPolling();
      return applied;
    } catch (error) {
      captureError(error);
      return false;
    } finally {
      if (currentOrder === orderNo.value && currentGeneration === generation) acting.value = false;
    }
  }

  /** 一次性取出托管跳转地址；只保存在内存，读取后立即清除。 */
  function takeVerificationActionUrl(verificationType: VerificationType): string {
    const current = journey.value?.verifications.find(item => item.verificationType === verificationType);
    if (!current) return '';
    const value = verificationActionUrls[current.verificationRequestId] || '';
    delete verificationActionUrls[current.verificationRequestId];
    return value;
  }

  async function confirmPlan(planId: string, planVersion: number): Promise<boolean> {
    if (!journey.value?.allowedActions.includes('CONFIRM_PLAN') || acting.value) return false;
    planRequestId ||= requestId('plan');
    const command: ConfirmPlanCommand = { confirmationRequestId: planRequestId, planId, planVersion };
    return runReceiptAction(command.confirmationRequestId, () => api.confirmInstallmentPlan(orderNo.value, command));
  }

  async function signContract(contractId: number, contractVersion: number, evidenceResourceRef: string, evidenceSha256: string): Promise<boolean> {
    if (!journey.value?.allowedActions.includes('SIGN_CONTRACT') || acting.value) return false;
    if (!/^oss:\/\/credit\/contract\/[A-Za-z0-9/_\-.]+$/.test(evidenceResourceRef) || evidenceResourceRef.includes('..') || !/^[0-9a-fA-F]{64}$/.test(evidenceSha256)) {
      errorCode.value = 'SIGN_EVIDENCE_REQUIRED';
      return false;
    }
    signRequestId ||= requestId('sign');
    const command: SignContractCommand = { signRequestId, contractId, contractVersion, evidenceResourceRef, evidenceSha256 };
    return runReceiptAction(signRequestId, () => api.signInstallmentContract(orderNo.value, command));
  }

  async function reviseContract(reason: string, evidence: IdentityEvidence = {}): Promise<boolean> {
    const contractId = journey.value?.contractId;
    const contractVersion = journey.value?.contractVersion;
    const normalizedReason = reason.trim();
    if (!contractId || !contractVersion || !journey.value?.allowedActions.includes('REVISE_CONTRACT') || acting.value) return false;
    if (!normalizedReason || normalizedReason.length > 500) {
      errorCode.value = 'REVISION_REASON_REQUIRED';
      return false;
    }
    if (!!evidence.evidenceResourceRef !== !!evidence.evidenceSha256
      || (evidence.evidenceResourceRef && (!/^oss:\/\/credit\/contract\/[A-Za-z0-9/_\-.]+$/.test(evidence.evidenceResourceRef)
        || evidence.evidenceResourceRef.includes('..') || !/^[0-9a-f]{64}$/i.test(evidence.evidenceSha256 || '')))) {
      errorCode.value = 'SIGN_EVIDENCE_REQUIRED';
      return false;
    }
    revisionRequestId ||= requestId('revision');
    const command: ReviseContractCommand = { revisionRequestId, contractId, contractVersion, reason: normalizedReason, ...evidence };
    await runReceiptAction(revisionRequestId, () => api.reviseInstallmentContract(orderNo.value, command));
    if (lastActionReceipt.value?.status !== 'REVISION_PENDING') return false;
    const nextVersion = lastActionReceipt.value.contractVersion;
    if (nextVersion !== undefined && journey.value?.contractVersion !== nextVersion) {
      errorCode.value = 'REVISION_RECOVERY_REQUIRED';
      return false;
    }
    revisionRequestId = '';
    return true;
  }

  async function runReceiptAction(expectedRequestId: string, action: () => Promise<{ data?: InstallmentActionReceipt }>): Promise<boolean> {
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    acting.value = true;
    errorCode.value = '';
    planExpired.value = false;
    lastActionReceipt.value = undefined;
    try {
      const response = await action();
      if (!response.data || response.data.actionRequestId !== expectedRequestId || currentOrder !== orderNo.value || currentGeneration !== generation) return false;
      lastActionReceipt.value = response.data;
      await refresh({ drafts: false, background: true });
      if (response.data.actionType !== 'CONSENT_REVOKE' && journey.value && isJourneyPolling(journey.value)) startPolling();
      if (response.data.status === 'SUCCESS') {
        if (expectedRequestId === planRequestId) planRequestId = '';
        if (expectedRequestId === signRequestId) signRequestId = '';
      }
      return response.data.status === 'SUCCESS';
    } catch (error) {
      if (isPlanExpired(error)) planExpired.value = true;
      captureError(error);
      return false;
    } finally {
      if (currentOrder === orderNo.value && currentGeneration === generation) acting.value = false;
    }
  }

  const supplementEvidenceTypes: Record<string, InstallmentFileReceipt['evidenceType']> = {
    INCOME: 'INCOME_DOCUMENT',
    IDENTITY: 'IDENTITY_DOCUMENT',
    ADDRESS: 'ADDRESS_DOCUMENT',
    EMPLOYMENT: 'EMPLOYMENT_DOCUMENT',
    OTHER: 'OTHER_SUPPLEMENT'
  };

  function clearSupplementRequest(requestId: string) {
    supplementRequestIds.value = Object.fromEntries(Object.entries(supplementRequestIds.value).filter(([, id]) => id !== requestId));
  }

  async function recoverSupplement(requestId: string): Promise<boolean> {
    if (!requestId || acting.value) return false;
    await runReceiptAction(requestId, () => api.getInstallmentSupplement(orderNo.value, requestId));
    if (lastActionReceipt.value?.status === 'SUCCESS') {
      clearSupplementRequest(requestId);
      return true;
    }
    return false;
  }

  async function uploadSupplement(requirement: InstallmentSupplement, file?: File, content: Record<string, unknown> = {}): Promise<boolean> {
    const existingRequestId = supplementRequestIds.value[requirement.itemCode];
    if (existingRequestId) return recoverSupplement(existingRequestId);
    const actual = journey.value?.requiredSupplements.find(item => item.itemCode === requirement.itemCode);
    if (!actual || actual.expired || actual.status === 'TIMEOUT') {
      errorCode.value = 'SUPPLEMENT_EXPIRED';
      return false;
    }
    if (uploading.value || acting.value || !journey.value?.allowedActions.includes('SUBMIT_SUPPLEMENT')) return false;
    const hasContent = Object.keys(content).length > 0;
    if (!file && !hasContent) {
      errorCode.value = 'SUPPLEMENT_CONTENT_REQUIRED';
      return false;
    }
    const evidenceType = file ? supplementEvidenceTypes[actual.itemCode] : undefined;
    if (file && !evidenceType) {
      errorCode.value = 'SUPPLEMENT_UNAVAILABLE';
      return false;
    }
    uploading.value = !!file;
    errorCode.value = '';
    try {
      const receipt = file && evidenceType ? await uploadEvidence(file, evidenceType) : undefined;
      if (file && !receipt) return false;
      const id = requestId('supplement');
      supplementRequestIds.value = { ...supplementRequestIds.value, [actual.itemCode]: id };
      const command: SubmitSupplementCommand = {
        requestId: id,
        itemCode: actual.itemCode,
        content,
        evidenceRefs: receipt ? [{ evidenceResourceRef: receipt.evidenceResourceRef, evidenceSha256: receipt.evidenceSha256 }] : []
      };
      uploading.value = false;
      await runReceiptAction(id, () => api.submitInstallmentSupplement(orderNo.value, command));
      if (lastActionReceipt.value?.itemCode && lastActionReceipt.value.itemCode !== actual.itemCode) {
        errorCode.value = 'OWNERSHIP_CONFLICT';
        return false;
      }
      if (lastActionReceipt.value?.status === 'SUCCESS') {
        clearSupplementRequest(id);
        return true;
      }
      return false;
    } catch (error) {
      captureError(error);
      return false;
    } finally {
      uploading.value = false;
    }
  }

  async function loadRepaymentPlan(): Promise<boolean> {
    if (!orderNo.value) return false;
    try {
      const response = await api.getInstallmentRepaymentPlan(orderNo.value);
      if (!response.data || response.data.mallOrderNo !== orderNo.value) {
        errorCode.value = 'OWNERSHIP_CONFLICT';
        return false;
      }
      const notDisbursed = ['NOT_DISBURSED', 'DISBURSING'].includes(response.data.loanStatus) || journey.value?.currentStep === 'DISBURSEMENT';
      repaymentPlan.value = { ...response.data, schedules: notDisbursed ? [] : response.data.schedules };
      return true;
    } catch (error) {
      captureError(error);
      return false;
    }
  }

  async function getContractContent(): Promise<InstallmentContractContent | undefined> {
    const contractId = journey.value?.contractId;
    const contractVersion = journey.value?.contractVersion;
    if (!orderNo.value || !contractId || !contractVersion || !journey.value?.allowedActions.includes('VIEW_CONTRACT')) return undefined;
    try {
      const response = await api.getInstallmentContractContent(orderNo.value, contractId, contractVersion, true);
      const content = response.data;
      if (!content || content.contractId !== contractId || content.contractVersion !== contractVersion) {
        errorCode.value = 'OWNERSHIP_CONFLICT';
        return undefined;
      }
      const downloadUrl = safeControlledUrl(content.downloadUrl);
      if (content.downloadUrl && (!downloadUrl || !content.expireTime || new Date(content.expireTime).getTime() <= Date.now())) {
        errorCode.value = 'CONTRACT_URL_EXPIRED';
        return undefined;
      }
      return { ...content, downloadUrl: downloadUrl || undefined };
    } catch (error) {
      captureError(error);
      return undefined;
    }
  }

  function upsertPayment(next: InstallmentPayment | undefined): boolean {
    if (!next || !next.paymentNo || !PAYMENT_NO_PATTERN.test(next.paymentNo) || next.mallOrderNo !== orderNo.value) return false;
    if (!['DOWN_PAYMENT', 'REPAYMENT'].includes(next.paymentType || '')) return false;
    payments.value = [next, ...payments.value.filter(item => item.paymentNo !== next.paymentNo)];
    return true;
  }

  async function loadPayments(paymentType?: InstallmentPaymentType): Promise<boolean> {
    if (!orderNo.value) return false;
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    const sequence = ++paymentQuerySequence;
    paymentLoading.value = true;
    try {
      const response = await api.getInstallmentPayments(currentOrder, paymentType);
      if (currentOrder !== orderNo.value || currentGeneration !== generation || sequence !== paymentQuerySequence) return false;
      const list = Array.isArray(response.data) ? response.data : [];
      if (list.some(item => !item || item.mallOrderNo !== currentOrder
        || !PAYMENT_NO_PATTERN.test(item.paymentNo || '') || (paymentType && item.paymentType !== paymentType))) {
        errorCode.value = 'OWNERSHIP_CONFLICT';
        paymentsStale.value = true;
        return false;
      }
      const base = paymentType ? payments.value.filter(item => item.paymentType !== paymentType) : [];
      const merged = new Map<string, InstallmentPayment>();
      for (const item of base) merged.set(item.paymentNo, item);
      for (const item of list) merged.set(item.paymentNo, item);
      payments.value = [...merged.values()];
      paymentsLoaded.value = true;
      paymentsStale.value = false;
      syncPaymentPolling();
      return true;
    } catch (error) {
      if (currentOrder === orderNo.value && currentGeneration === generation) {
        paymentsStale.value = true;
        captureError(error);
      }
      return false;
    } finally {
      if (currentOrder === orderNo.value && currentGeneration === generation && sequence === paymentQuerySequence) paymentLoading.value = false;
    }
  }

  async function refreshPayment(paymentNo: string): Promise<boolean> {
    if (!orderNo.value || !PAYMENT_NO_PATTERN.test(paymentNo)) return false;
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    errorCode.value = '';
    try {
      const response = await api.getInstallmentPayment(currentOrder, paymentNo);
      if (currentOrder !== orderNo.value || currentGeneration !== generation) return false;
      if (!response.data || response.data.paymentNo !== paymentNo || !upsertPayment(response.data)) {
        errorCode.value = 'OWNERSHIP_CONFLICT';
        paymentsStale.value = true;
        return false;
      }
      paymentsStale.value = false;
      syncPaymentPolling();
      return true;
    } catch (error) {
      if (currentOrder === orderNo.value && currentGeneration === generation) {
        paymentsStale.value = true;
        captureError(error);
      }
      return false;
    }
  }

  async function recoverPayment(paymentNo: string): Promise<boolean> {
    if (!orderNo.value || paymentActing.value || !PAYMENT_NO_PATTERN.test(paymentNo)) return false;
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    paymentActing.value = true;
    errorCode.value = '';
    try {
      const response = await api.recoverInstallmentPayment(currentOrder, paymentNo);
      if (currentOrder !== orderNo.value || currentGeneration !== generation) return false;
      if (!response.data || response.data.paymentNo !== paymentNo || !upsertPayment(response.data)) {
        errorCode.value = 'OWNERSHIP_CONFLICT';
        paymentsStale.value = true;
        return false;
      }
      paymentsStale.value = false;
      await refresh({ drafts: false, background: true });
      if (currentOrder !== orderNo.value || currentGeneration !== generation) return false;
      if (['REPAYMENT', 'COMPLETED'].includes(journey.value?.currentStep || '')) await loadRepaymentPlan();
      syncPaymentPolling();
      return true;
    } catch (error) {
      if (currentOrder === orderNo.value && currentGeneration === generation) {
        paymentsStale.value = true;
        captureError(error);
      }
      return false;
    } finally {
      if (currentOrder === orderNo.value && currentGeneration === generation) paymentActing.value = false;
    }
  }

  /** 外部支付页返回或浏览器刷新后只按原支付单查单恢复，不重新创建支付。 */
  async function recoverExternalReturn(preferredPaymentNo?: string): Promise<boolean> {
    if (!orderNo.value) return false;
    const preferred = typeof preferredPaymentNo === 'string' && PAYMENT_NO_PATTERN.test(preferredPaymentNo) ? preferredPaymentNo : '';
    if (preferred) return recoverPayment(preferred);
    const target = payments.value.find(item => isPaymentRecoverable(item));
    if (target) return recoverPayment(target.paymentNo);
    const fallback = journey.value?.downPaymentPaymentNo || '';
    if (fallback && PAYMENT_NO_PATTERN.test(fallback)) return recoverPayment(fallback);
    return false;
  }

  async function startDownPayment(channel: string): Promise<boolean> {
    if (!orderNo.value || paymentActing.value) return false;
    if (!journey.value?.allowedActions.includes('PAY_DOWN_PAYMENT')) {
      errorCode.value = 'PAYMENT_NOT_ALLOWED';
      return false;
    }
    const normalized = (channel || '').trim().toUpperCase();
    if (!PAYMENT_CHANNELS.includes(normalized)) {
      errorCode.value = 'PAYMENT_CHANNEL_INVALID';
      return false;
    }
    const signature = `DOWN_PAYMENT|${normalized}`;
    if (!downPaymentRequest || downPaymentRequest.signature !== signature) {
      downPaymentRequest = { signature, requestId: requestId('down') };
    }
    const command = { requestId: downPaymentRequest.requestId, channel: normalized };
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    paymentActing.value = true;
    errorCode.value = '';
    try {
      const response = await api.startInstallmentDownPayment(currentOrder, command);
      if (currentOrder !== orderNo.value || currentGeneration !== generation) return false;
      if (!response.data || response.data.paymentType !== 'DOWN_PAYMENT' || !upsertPayment(response.data)) {
        errorCode.value = 'OWNERSHIP_CONFLICT';
        return false;
      }
      if (isPaymentFinalSuccess(response.data) || ['FAILED', 'EXPIRED'].includes(response.data.status)) downPaymentRequest = undefined;
      await refresh({ drafts: false, background: true });
      syncPaymentPolling();
      return true;
    } catch (error) {
      if (currentOrder === orderNo.value && currentGeneration === generation) captureError(error);
      return false;
    } finally {
      if (currentOrder === orderNo.value && currentGeneration === generation) paymentActing.value = false;
    }
  }

  async function startRepayment(input: RepaymentInput): Promise<boolean> {
    if (!orderNo.value || paymentActing.value) return false;
    if (!journey.value?.allowedActions.includes('START_REPAYMENT')) {
      errorCode.value = 'PAYMENT_NOT_ALLOWED';
      return false;
    }
    const channel = (input.channel || '').trim().toUpperCase();
    if (!PAYMENT_CHANNELS.includes(channel)) {
      errorCode.value = 'PAYMENT_CHANNEL_INVALID';
      return false;
    }
    const rawAmount = Number(input.amount);
    if (!Number.isFinite(rawAmount) || rawAmount <= 0 || Math.abs(Math.round(rawAmount * 100) - rawAmount * 100) > 1e-6) {
      errorCode.value = 'PAYMENT_AMOUNT_INVALID';
      return false;
    }
    const amount = Math.round(rawAmount * 100) / 100;
    const earlySettlement = input.earlySettlement === true;
    if (earlySettlement && input.periodNo !== undefined) {
      errorCode.value = 'EARLY_REPAYMENT_PERIOD_INVALID';
      return false;
    }
    if (input.periodNo !== undefined && (!Number.isInteger(input.periodNo) || input.periodNo < 1)) {
      errorCode.value = 'PAYMENT_AMOUNT_INVALID';
      return false;
    }
    const billNo = (input.billNo || '').trim() || journey.value?.billNo || repaymentPlan.value?.billNo || '';
    if (!billNo) {
      errorCode.value = 'REPAYMENT_BILL_UNAVAILABLE';
      return false;
    }
    const signature = JSON.stringify(['REPAYMENT', channel, amount.toFixed(2), billNo, input.periodNo ?? null, input.repayApplyId ?? null, earlySettlement]);
    if (!repaymentRequest || repaymentRequest.signature !== signature) {
      repaymentRequest = { signature, requestId: requestId('repay') };
    }
    const command = {
      requestId: repaymentRequest.requestId,
      channel,
      amount,
      billNo,
      ...(input.periodNo !== undefined ? { periodNo: input.periodNo } : {}),
      ...(input.repayApplyId !== undefined ? { repayApplyId: input.repayApplyId } : {}),
      ...(earlySettlement ? { earlySettlement: true } : {})
    };
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    paymentActing.value = true;
    errorCode.value = '';
    try {
      const response = await api.startInstallmentRepayment(currentOrder, command);
      if (currentOrder !== orderNo.value || currentGeneration !== generation) return false;
      if (!response.data || response.data.paymentType !== 'REPAYMENT' || !upsertPayment(response.data)) {
        errorCode.value = 'OWNERSHIP_CONFLICT';
        return false;
      }
      if (isPaymentFinalSuccess(response.data) || ['FAILED', 'EXPIRED'].includes(response.data.status)) repaymentRequest = undefined;
      await refresh({ drafts: false, background: true });
      if (currentOrder !== orderNo.value || currentGeneration !== generation) return false;
      await loadRepaymentPlan();
      syncPaymentPolling();
      return true;
    } catch (error) {
      if (currentOrder === orderNo.value && currentGeneration === generation) captureError(error);
      return false;
    } finally {
      if (currentOrder === orderNo.value && currentGeneration === generation) paymentActing.value = false;
    }
  }

  function startPaymentPolling() {
    if (paymentPolling.value || !orderNo.value) return;
    if (!payments.value.some(item => isPaymentPolling(item.status))) return;
    paymentPolling.value = true;
    paymentPollingExhausted.value = false;
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    let attempts = 0;
    const tick = async () => {
      paymentPollTimer = undefined;
      if (currentOrder !== orderNo.value || currentGeneration !== generation) return stopPaymentPolling();
      attempts += 1;
      const targets = payments.value.filter(item => isPaymentPolling(item.status)).map(item => item.paymentNo);
      for (const paymentNo of targets) {
        if (currentOrder !== orderNo.value || currentGeneration !== generation) return stopPaymentPolling();
        try {
          const response = await api.getInstallmentPayment(currentOrder, paymentNo);
          if (currentOrder !== orderNo.value || currentGeneration !== generation) return stopPaymentPolling();
          if (response.data) upsertPayment(response.data);
        } catch (error) {
          if (currentOrder === orderNo.value && currentGeneration === generation) captureError(error);
        }
      }
      if (currentOrder !== orderNo.value || currentGeneration !== generation) return stopPaymentPolling();
      if (!payments.value.some(item => isPaymentPolling(item.status))) {
        stopPaymentPolling();
        await refresh({ drafts: false, background: true });
        if (currentOrder === orderNo.value && currentGeneration === generation
          && ['REPAYMENT', 'COMPLETED'].includes(journey.value?.currentStep || '')) await loadRepaymentPlan();
        return;
      }
      if (attempts >= MAX_PAYMENT_POLL_ATTEMPTS) {
        paymentPollingExhausted.value = true;
        return stopPaymentPolling();
      }
      paymentPollTimer = setTimeout(tick, PAYMENT_POLL_INTERVAL_MS);
    };
    paymentPollTimer = setTimeout(tick, PAYMENT_POLL_INTERVAL_MS);
  }

  function syncPaymentPolling() {
    if (payments.value.some(item => isPaymentPolling(item.status))) startPaymentPolling();
    else stopPaymentPolling();
  }

  function startPolling() {
    if (polling.value || !orderNo.value || !journey.value || !isJourneyPolling(journey.value)) return;
    polling.value = true;
    pollingExhausted.value = false;
    const currentOrder = orderNo.value;
    const currentGeneration = generation;
    let attempts = 0;
    const tick = async () => {
      if (currentOrder !== orderNo.value || currentGeneration !== generation) return stopPolling();
      attempts += 1;
      await refresh({ drafts: false, background: true });
      if (currentOrder !== orderNo.value || currentGeneration !== generation) return stopPolling();
      if (!journey.value || !isJourneyPolling(journey.value) || attempts >= MAX_POLL_ATTEMPTS) {
        pollingExhausted.value = attempts >= MAX_POLL_ATTEMPTS && !!journey.value && isJourneyPolling(journey.value);
        return stopPolling();
      }
      pollTimer = setTimeout(tick, POLL_INTERVAL_MS);
    };
    pollTimer = setTimeout(tick, POLL_INTERVAL_MS);
  }

  function dispose() {
    generation += 1;
    querySequence += 1;
    draftSequence += 1;
    stopPolling();
    stopPaymentPolling();
  }

  return {
    orderNo, journey, application, draftVersions, activeSection, fieldErrors, lastErrorField, loading, saving, submitting, acting, uploading, polling,
    pollingExhausted, draftConflict, planExpired, errorCode, editable, signed, lastActionReceipt, lastSubmission, repaymentPlan, supplementRequestIds,
    payments, paymentsLoaded, paymentsStale, paymentLoading, paymentActing, paymentPolling, paymentPollingExhausted,
    activate, load, refresh, loadDrafts, recoverDraft, setActiveSection, saveSection, submitApplication, updateDocument, uploadDocument, uploadSignature,
    grantConsent, revokeConsent, startBehaviorTracking, trackBehaviorFieldChange, trackBehaviorCopyPaste,
    startVerification, takeVerificationActionUrl, recoverVerification, confirmPlan, signContract, reviseContract, uploadSupplement, recoverSupplement, loadRepaymentPlan, getContractContent,
    loadPayments, refreshPayment, recoverPayment, recoverExternalReturn, startDownPayment, startRepayment, startPaymentPolling, stopPaymentPolling,
    startPolling, stopPolling, clearSensitiveState, dispose
  };
});
