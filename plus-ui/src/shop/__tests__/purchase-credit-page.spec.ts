import { readFileSync } from 'node:fs';
import { compileScript, compileTemplate, parse } from '@vue/compiler-sfc';
import { describe, expect, it } from 'vitest';

const source = readFileSync(new URL('../purchase/views/credit.vue', import.meta.url), 'utf8');

describe('versioned purchase credit H5 page', () => {
  it('compiles as an SFC without parse or template errors', () => {
    const parsed = parse(source, { filename: 'credit.vue' });
    expect(parsed.errors).toEqual([]);
    expect(() => compileScript(parsed.descriptor, { id: 'purchase-credit' })).not.toThrow();
    const template = compileTemplate({ source: parsed.descriptor.template!.content, filename: 'credit.vue', id: 'purchase-credit' });
    expect(template.errors).toEqual([]);
  });

  it('uses new versioned commands for draft, submit, confirm and sign instead of old journey endpoints', () => {
    expect(source).toContain('purchaseApi.saveCreditDraft');
    expect(source).toContain('purchaseApi.submitCreditApplication');
    expect(source).toContain('purchaseApi.confirmCreditOffer');
    expect(source).toContain('purchaseApi.signCreditOffer');
    expect(source).toContain('purchaseApi.getPurchaseProgress');
    expect(source).not.toContain('confirmInstallmentPlan');
    expect(source).not.toContain('signInstallmentContract');
  });

  it('lets customers upload the five required vehicle photos on the delivery step', () => {
    expect(source).toContain('vehicleEvidenceCodes');
    for (const code of ['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT']) {
      expect(source).toContain(`'${code}'`);
    }
    expect(source).toContain('purchaseApi.getVehicleEvidence(orderNo)');
    expect(source).toContain('purchaseApi.saveVehicleEvidence(orderNo');
    expect(source).toContain('prepareInstallmentImage(file)');
    expect(source).toContain('uploadInstallmentFile(prepared.file, orderNo, code)');
    expect(source).toContain('InstallmentImageError');
    expect(source).toContain('vehicleEvidenceLabel');
    expect(source).toContain("shop.purchase.credit.vehicleEvidence.title");
  });

  it('recovers original identity request ids and uses controlled liveness capture for face match', () => {
    expect(source).toContain('getInstallmentIdentity(orderNo, requestId)');
    expect(source).toContain('captureResourceRef');
    expect(source).toContain('captureSha256');
    expect(source).toContain('recoverInstallmentPayment');
    expect(source).toContain("identityStatus[type] === 'PASS'");
    expect(source).toContain('identityRecords[type] = result');
  });

  it('lets liveness and face match buttons reach the backend before local evidence exists', () => {
    expect(source).toContain('if (proof.ref && proof.sha)');
    expect(source).not.toContain('return show(type === \'FACE_MATCH\'');
  });

  it('stays on the delivery step to upload vehicle evidence after down payment success', () => {
    const start = source.indexOf('async function handleDownPaymentSuccess()');
    const end = source.indexOf('onMounted(', start);
    const body = source.slice(start, end);

    expect(body).toContain('await load();');
    expect(body).toContain("showAndToast(t('shop.purchase.credit.paymentSuccess'), 'success')");
    expect(body).not.toContain('backToProcess');
    expect(body).not.toContain('router.push');
    expect(source).toContain("if (step.value === 'DELIVERY') await loadVehicleEvidence();");
  });

  it('shows a waiting state instead of a load error while the credit draft is pending', () => {
    expect(source).toContain('state.value = credit || null');
    expect(source).toContain("shop.purchase.credit.draftPending");
  });

  it('uses a dropdown for selectable repayment terms instead of a number stepper', () => {
    expect(source).not.toContain('<el-input-number v-model="selection.term"');
    expect(source).toContain('<el-select v-model="selection.term" class="plan-select__term">');
    expect(source).toContain('v-for="term in termOptions"');
    expect(source).toContain(":label=\"t('shop.installment.plan.months', { n: term })\"");
    expect(source).toContain('creditTermOptions(termMin.value, termMax.value)');
    expect(source).toContain('preferredCreditTerm(planTerm || 12, termOptions.value)');
  });

  it('requires reading the generated contract to the end before signature upload and signing', () => {
    expect(source).toContain('getInstallmentContractContent(orderNo, contractId, contractVersion, true)');
    expect(source).toContain(':srcdoc="contractDocument.htmlContent"');
    expect(source).toContain('sandbox="allow-same-origin"');
    expect(source).toContain('@load="onContractFrameLoad"');
    expect(source).toContain('root.scrollTop + root.clientHeight >= root.scrollHeight - 8');
    expect(source).toContain(':disabled="!contractReadComplete"');
    expect(source).toContain('contractReadConfirmed: true');
    expect(source).toContain('contractContentSha256: contractDocument.value.contentSha256');
    expect(source).toContain("t('shop.purchase.credit.contractReader.uploadLocked')");
  });

  it('shows the server projected installment stages below the title without blocking credit recovery', () => {
    const title = source.indexOf("<h1>{{ t('shop.purchase.credit.title') }}</h1>");
    const progress = source.indexOf('<section v-if="journey" class="shop-card purchase-credit__progress"');
    const alert = source.indexOf('<el-alert v-if="message"');

    expect(title).toBeGreaterThan(-1);
    expect(progress).toBeGreaterThan(title);
    expect(progress).toBeLessThan(alert);
    expect(source).toContain('getInstallmentJourney(orderNo).catch(() => null)');
    expect(source).toContain("journeyResponse?.data || null");
    expect(source).toContain(':current-stage="displayProgressStage"');
    expect(source).toContain("if (step.value === 'FORM') return 'DRAFT' as const");
    expect(source).toContain("if (step.value === 'IDENTITY') return 'IDENTITY' as const");
    expect(source).toContain('InstallmentProgress');
  });

  it('keeps a verified submit draft in the identity stage and restores its verification records', () => {
    expect(source).toContain('const step = computed(() => creditPageStage(state.value));');
    expect(source).toContain("if (step.value === 'IDENTITY') await refreshIdentities();");
    expect(source).toContain("return identityConfirmation.value || identityStatus[type] === 'PASS';");
    expect(source).toContain("'is-complete': canRunOcr || identityConfirmation");
    expect(source).toContain("'is-locked': !unlocked && !passed");
    expect(source).not.toContain("mode.value = 'FORM'");
    expect(source).not.toContain("mode.value = 'IDENTITY'");
  });

  it('guides identity verification through gated OCR, liveness and face comparison interactions', () => {
    expect(source).toContain('const canRunOcr = computed(() => !!uploaded.INE_FRONT && !!uploaded.INE_BACK)');
    expect(source).toContain(":disabled=\"!canRunOcr || !!identityPending.OCR\"");
    expect(source).toContain(":disabled=\"!identityPassed('OCR') || !!identityPending.LIVENESS\"");
    expect(source).toContain(":disabled=\"!identityPassed('LIVENESS') || !!identityPending.FACE_MATCH\"");
    expect(source).toContain('identity-capture__frame');
    expect(source).toContain('identity-compare');
    expect(source).toContain('async function captureLiveness()');
    expect(source).toContain('async function compareFace()');
    expect(source).toContain('await startInstallmentIdentity(orderNo, payload)');
    expect(source).toContain('resetIdentityProgress()');
  });

  it('restores the latest saved credit draft when returning to the page', () => {
    expect(source).toContain('purchaseApi.getCreditDraft(orderNo)');
    expect(source).toContain('restoreInstallmentApplication(application');
    expect(source).toContain("onMounted(() => load({ restoreDraft: true }))");
    expect(source).toContain("consent.value = restored.consents.some(item => item.consentType !== 'BEHAVIOR_EVENT')");
    expect(source).toContain("behaviorConsent.value = restored.consents.some(item => item.consentType === 'BEHAVIOR_EVENT')");
  });

  it('collects truthful H5 device basics and uploads behavior events only with explicit saved consent', () => {
    expect(source).toContain('collectShopDeviceInfo');
    expect(source).toContain('device: initialDevice');
    expect(source).toContain('createBehaviorTracker');
    expect(source).toContain('reportCreditBehaviorEvents');
    expect(source).toContain('behaviorConsent');
    expect(source).toContain('ensureBehaviorConsentPersisted');
    expect(source).toContain('uploadBehaviorEvents');
    expect(source).toContain('@change="onFieldChange"');
    expect(source).toContain('@copy="onClipboard"');
    expect(source).toContain('@paste="onClipboard"');
    expect(source).toContain("shop.purchase.credit.behaviorConsent");
    expect(source).toContain('catch');
  });

  it('keeps formal submission in the identity confirmation area instead of the profile form', () => {
    const formStart = source.indexOf('<template v-else-if="step === \'FORM\'">');
    const identityStart = source.indexOf('<template v-else-if="step === \'IDENTITY\'">');
    const form = source.slice(formStart, identityStart);

    expect(form).toContain('@click="saveAndStartIdentity"');
    expect(form).not.toContain('@click="confirmFormalSubmit"');
    expect(source).toContain('<div v-if="identityConfirmation" class="credit-identity-confirm" role="status">');
    expect(source).toContain('@click="confirmFormalSubmit"');
    expect(source).toContain(':loading="submitting"');
    expect(source).toContain(':disabled="saving"');
    expect(source).toContain('state.value?.requiredConsentType');
    expect(source).toContain('evidence: `web-checkbox:v1:${consentTime}`');
  });

  it('separates saving and identity checks from an explicit guarded formal submission', () => {
    const saveStart = source.indexOf('async function saveAndStartIdentity()');
    const confirmStart = source.indexOf('async function confirmFormalSubmit()');
    const identityStart = source.indexOf("async function identity(type: 'OCR' | 'LIVENESS' | 'FACE_MATCH'): Promise<boolean>");
    const confirmOfferStart = source.indexOf('async function confirmOffer()');
    const saveStartBody = source.slice(saveStart, confirmStart);
    const confirmBody = source.slice(confirmStart, identityStart);
    const identityBody = source.slice(identityStart, confirmOfferStart);

    expect(saveStartBody).toContain('if (!prepare()) return;');
    expect(saveStartBody).toContain('await saveDraft();');
    expect(saveStartBody).not.toContain('submitCreditApplication');
    expect(confirmBody).toContain('if (saving.value || submitting.value) return;');
    expect(confirmBody).toContain('if (!identityConfirmation.value) return;');
    expect(confirmBody).toContain('submitting.value = true;');
    expect(confirmBody).toContain('purchaseApi.submitCreditApplication(orderNo');
    expect(confirmBody).toContain('await load();');
    expect(confirmBody).not.toContain('saveDraft(');
    expect(confirmBody).not.toContain('saveCreditDraft');
    expect(identityBody).not.toContain('confirmFormalSubmit');
    expect(identityBody).not.toContain('submitCreditApplication');
  });

  it('saves partial drafts without full submit validation and shows visible feedback', () => {
    expect(source).toContain('cleanDraftValue(buildSubmitPayload(app, \'draft\'))');
    expect(source).toContain("shop.purchase.credit.draftSavedPartial");
    expect(source).toContain('ElMessage.error');
    expect(source).toContain('scrollToTop');
  });

  it('reuses the original submit request id for retries and clears it after success or state change', () => {
    expect(source).toContain('purchase-credit:submit:');
    expect(source).toContain('getSubmitRequestId');
    expect(source).toContain('ensureSubmitRequestId');
    expect(source).toContain('clearSubmitRequestId');
    expect(source).toContain('submitPayloadKey');
    expect(source).toContain('syncSubmittedConsent(!!getSubmitRequestId())');
  });

  it('keeps the original submit identity and payload when a formal submission fails or is uncertain', () => {
    const confirmStart = source.indexOf('async function confirmFormalSubmit()');
    const confirmEnd = source.indexOf("async function identity(type: 'OCR' | 'LIVENESS' | 'FACE_MATCH'): Promise<boolean>");
    const body = source.slice(confirmStart, confirmEnd);
    const tryStart = body.indexOf('try {');
    const catchStart = body.indexOf('} catch');
    const success = body.slice(tryStart, catchStart);
    const failure = body.slice(catchStart);
    const submitAt = success.indexOf('await purchaseApi.submitCreditApplication(orderNo');

    expect(success.indexOf('localStorage.setItem(submitPayloadKey()')).toBeGreaterThan(-1);
    expect(success.indexOf('localStorage.setItem(submitPayloadKey()')).toBeLessThan(submitAt);
    expect(success.slice(submitAt)).toContain('clearSubmitRequestId();');
    expect(failure).not.toContain('clearSubmitRequestId');
    expect(failure).toContain('await load();');
    expect(failure).toContain("state.value?.latestVersionStatus && state.value.latestVersionStatus !== 'DRAFT'");
    expect(failure).toContain("showAndToast(failure, 'error');");
  });

  it('blocks duplicate save/submit requests while the previous request is in flight', () => {
    expect(source).toContain('const saving = ref(false);');
    expect(source).toContain('const submitting = ref(false);');
    expect(source).toContain('if (saving.value || submitting.value) return;');
    expect(source).toContain(':loading="saving"');
    expect(source).toContain(':disabled="submitting"');
    expect(source).toContain(':loading="submitting"');
  });

  it('renders readable offer and risk result panels instead of raw plan JSON', () => {
    expect(source).not.toContain('JSON.stringify(state?.plan');
    expect(source).not.toContain('<pre>');
    expect(source).toContain('CreditOfferPanel');
    expect(source).toContain('CreditResultPanel');
    expect(source).toContain('normalizeCreditPlan');
    expect(source).toContain('confirming');
    expect(source).toContain('ShopPurchaseProcess');
  });

  it.each(['CreditOfferPanel.vue', 'CreditResultPanel.vue'])('%s compiles as an SFC', file => {
    const panel = readFileSync(new URL(`../purchase/components/${file}`, import.meta.url), 'utf8');
    const parsed = parse(panel, { filename: file });
    expect(parsed.errors).toEqual([]);
    expect(() => compileScript(parsed.descriptor, { id: file.replace(/\W/g, '-') })).not.toThrow();
    const template = compileTemplate({
      source: parsed.descriptor.template!.content,
      filename: file,
      id: file.replace(/\W/g, '-')
    });
    expect(template.errors).toEqual([]);
  });

  it('shows plan details, expiry, and approval status on the confirm panel', () => {
    const panel = readFileSync(new URL('../purchase/components/CreditOfferPanel.vue', import.meta.url), 'utf8');
    expect(panel).toContain('PlanDetails');
    expect(panel).toContain('show-schedule');
    expect(panel).toContain('shop.purchase.credit.offer.approvalResult');
    expect(panel).toContain('isCreditOfferExpired');
    expect(panel).toContain('canConfirmCreditOffer');
    expect(panel).toContain('isPlanAmountConsistent');
    expect(panel).toContain(':disabled="!canConfirm || confirming"');
  });

  it('offers idempotent renewal only from server-granted actions', () => {
    const page = readFileSync(new URL('../purchase/views/credit.vue', import.meta.url), 'utf8');
    const offer = readFileSync(new URL('../purchase/components/CreditOfferPanel.vue', import.meta.url), 'utf8');
    const result = readFileSync(new URL('../purchase/components/CreditResultPanel.vue', import.meta.url), 'utf8');
    expect(page).toContain('renewCreditOffer');
    expect(page).toContain('state.value.canRenew !== true');
    expect(page).toContain('purchase-credit:renew:');
    expect(page).toContain('offerVersion: state.value.offerVersion');
    expect(offer).toContain('v-if="state?.canRenew"');
    expect(result).toContain('v-if="canRenew"');
  });

  it('shows assisted loan status after pickup and redirects repayment to the loan view', () => {
    expect(source).toContain('credit?.orderStatus');
    expect(source).toContain("['REPAYING', 'COMPLETED'].includes(credit?.orderStatus || '')");
    expect(source).toContain("name: 'ShopInstallmentEntry'");
    expect(source).toContain("['DISBURSING', 'LOAN_REJECTED', 'REPAYING', 'COMPLETED'].includes(orderStatus)");
    expect(source).toContain('downPaymentRequired');
    expect(source).toContain('downPayment <= 0');
  });

  it('routes order detail installment entry through the shared source-aware helper', () => {
    const orderDetail = readFileSync(new URL('../views/order-detail.vue', import.meta.url), 'utf8');
    const parsed = parse(orderDetail, { filename: 'order-detail.vue' });
    expect(parsed.errors).toEqual([]);
    expect(() => compileScript(parsed.descriptor, { id: 'shop-order-detail' })).not.toThrow();
    expect(orderDetail).toContain("import { installmentEntryTarget } from '@/shop/installment/routing'");
    expect(orderDetail).toContain('router.push(installmentEntryTarget({');
    expect(orderDetail).toContain('source: order.value.source');
    expect(orderDetail).toContain('orderStatus: order.value.status');
  });

  it('shows disbursement and repayment progress instead of stale delivery prompt after delivery confirmation', () => {
    const process = readFileSync(new URL('../purchase/views/process.vue', import.meta.url), 'utf8');
    const parsed = parse(process, { filename: 'process.vue' });
    expect(parsed.errors).toEqual([]);
    expect(() => compileScript(parsed.descriptor, { id: 'purchase-process' })).not.toThrow();
    const template = compileTemplate({ source: parsed.descriptor.template!.content, filename: 'process.vue', id: 'purchase-process' });
    expect(template.errors).toEqual([]);
    expect(process).toContain('isPostDelivery(order)');
    expect(process).toContain("codeLabel('purchaseLoanStatus', order.status)");
    expect(process).toContain("['DISBURSING', 'LOAN_REJECTED', 'REPAYING', 'COMPLETED']");
    expect(process).toContain('retryPurchaseLoan');
    expect(process).toContain("shop.purchase.retryLoan");
    expect(source).toContain('deliveryProgressText');
    expect(source).toContain("codeLabel('purchaseLoanStatus', 'DISBURSING')");
  });

  it('links repaying and completed flow orders to the loan repayment view', () => {
    const processView = readFileSync(new URL('../purchase/views/process.vue', import.meta.url), 'utf8');
    expect(processView).toContain('canViewLoanRepayment(order)');
    expect(processView).toContain('openLoanRepayment(order)');
    expect(processView).toContain("['REPAYING', 'COMPLETED']");
    expect(processView).toContain("name: 'ShopInstallmentEntry'");
    expect(processView).toContain('shop.purchase.viewLoanRepayment');
  });

  it('covers rejection, manual review, supplement, technical failure and unavailable offer results', () => {
    const panel = readFileSync(new URL('../purchase/components/CreditResultPanel.vue', import.meta.url), 'utf8');
    for (const token of ['MANUAL', 'SUPPLEMENT', 'REJECTED', 'TECHNICAL_FAILURE', 'BLOCKED', 'OFFER_UNAVAILABLE',
      'supplementItems', 'creditOfferUnavailableReason', 'supplementDeadline']) {
      expect(panel).toContain(token);
    }
  });
});
