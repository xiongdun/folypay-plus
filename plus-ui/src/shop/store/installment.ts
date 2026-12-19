import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import router from '@/router';
import { removeToken } from '@/utils/auth';
import { SHOP_LOGIN_PATH } from '@/shop/router';
import { useShopStore } from '@/shop/store/shop';
import * as api from '@/shop/installment/api';
import { isDraftConflict, isPlanExpired, readInstallmentError } from '@/shop/installment/errors';
import { applyDraftSection, buildSubmitPayload, createEmptyApplication, serializeDraftSection } from '@/shop/installment/model';
import { canEditApplication, isJourneyPolling, safeShopRedirect, shouldApplyProjection } from '@/shop/installment/routing';
import { safeControlledUrl } from '@/shop/installment/presentation';
import type {
  ConfirmPlanCommand,
  InstallmentActionReceipt,
  InstallmentApplicationData,
  InstallmentDocument,
  InstallmentDraftSection,
  InstallmentFileReceipt,
  InstallmentJourney,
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

const SECTIONS: InstallmentDraftSection[] = ['PERSONAL', 'ADDRESS', 'EMPLOYMENT', 'CONTACTS', 'BANK', 'DOCUMENTS', 'CONSENTS'];
const MAX_POLL_ATTEMPTS = 20;
const POLL_INTERVAL_MS = 3000;

function requestId(prefix: string): string {
  return `${prefix}-${crypto.randomUUID()}`;
}

export interface IdentityEvidence {
  evidenceResourceRef?: string;
  evidenceSha256?: string;
  documentHash?: string;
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

  let generation = 0;
  let querySequence = 0;
  let draftSequence = 0;
  let pollTimer: ReturnType<typeof setTimeout> | undefined;
  let submitPromise: Promise<boolean> | undefined;
  let applicationRequestId = '';
  let planRequestId = '';
  let signRequestId = '';
  let revisionRequestId = '';
  const verificationRequestIds: Partial<Record<VerificationType, string>> = {};
  const consentRevokeRequestIds: Record<string, string> = {};

  const editable = computed(() => canEditApplication(journey.value));
  const signed = computed(() => ['SIGNED', 'COMPLETED'].includes(journey.value?.contractStatus || ''));

  function stopPolling() {
    if (pollTimer !== undefined) clearTimeout(pollTimer);
    pollTimer = undefined;
    polling.value = false;
  }

  function clearSensitiveState() {
    stopPolling();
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
    for (const key of Object.keys(consentRevokeRequestIds)) delete consentRevokeRequestIds[key];
  }

  function handleSessionExpired(error: unknown): boolean {
    if (readInstallmentError(error).status !== 401) return false;
    const redirect = safeShopRedirect(router.currentRoute.value.fullPath);
    clearSensitiveState();
    orderNo.value = '';
    removeToken();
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
        if (!(await saveAllSections())) return false;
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
    const consent = {
      consentType,
      noticeVersion,
      consentMethod: 'EXPRESS' as const,
      consentTime: new Date().toISOString()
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
    const effectiveEvidence: IdentityEvidence = {
      evidenceResourceRef: evidence.evidenceResourceRef || document?.fileUrl,
      evidenceSha256: evidence.evidenceSha256 || document?.evidenceSha256,
      documentHash: evidence.documentHash || document?.documentHash
    };
    if (verificationType === 'OCR' && (!effectiveEvidence.evidenceResourceRef || !effectiveEvidence.evidenceSha256 || !effectiveEvidence.documentHash)) {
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
  }

  return {
    orderNo, journey, application, draftVersions, activeSection, fieldErrors, lastErrorField, loading, saving, submitting, acting, uploading, polling,
    pollingExhausted, draftConflict, planExpired, errorCode, editable, signed, lastActionReceipt, lastSubmission, repaymentPlan, supplementRequestIds,
    activate, load, refresh, loadDrafts, recoverDraft, setActiveSection, saveSection, submitApplication, updateDocument, uploadDocument, uploadSignature,
    grantConsent, revokeConsent, startVerification, recoverVerification, confirmPlan, signContract, reviseContract, uploadSupplement, recoverSupplement, loadRepaymentPlan, getContractContent,
    startPolling, stopPolling, clearSensitiveState, dispose
  };
});
