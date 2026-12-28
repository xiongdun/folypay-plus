<template>
  <div class="shop-page purchase-credit" @change="onFieldChange" @copy="onClipboard" @paste="onClipboard">
    <div class="shop-container purchase-credit__body">
      <h1>{{ t('shop.purchase.credit.title') }}</h1>
      <section v-if="journey" class="shop-card purchase-credit__progress" :aria-label="t('shop.installment.title')">
        <InstallmentProgress
          :current-stage="journey.progressStage ?? journey.currentStep"
          :result-target="resultTarget"
        />
      </section>
      <el-alert v-if="message" :title="message" :type="messageType" :closable="false" />
      <template v-if="notFound">
        <section class="shop-card">
          <el-result icon="warning" :title="t('shop.purchase.credit.notFound')" :sub-title="t('shop.purchase.credit.notFoundHint')">
            <template #extra>
              <el-button class="shop-tap" type="primary" @click="router.push({ name: 'ShopInstallments' })">{{ t('shop.installment.listTitle') }}</el-button>
            </template>
          </el-result>
        </section>
      </template>

      <template v-else-if="step === 'FORM'">
        <section class="shop-card">
          <h2>1. {{ t('shop.installment.section.personal') }}</h2>
          <el-form label-position="top">
            <el-form-item :label="t('shop.installment.form.name')"><el-input v-model="app.customerInfo.customerName" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.mobile')"><el-input v-model="app.customerInfo.mobile" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.curp')"><el-input v-model="app.customerInfo.curp" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.rfc')"><el-input v-model="app.customerInfo.rfc" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.ine')"><el-input v-model="app.customerInfo.ine" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.documentNumber')"><el-input v-model="app.customerInfo.documentNumber" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.birthday')"><el-date-picker v-model="app.customerInfo.birthday" value-format="YYYY-MM-DD" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.email')"><el-input v-model="app.customerInfo.email" /></el-form-item>
            <h2>2. {{ t('shop.installment.section.address') }}</h2>
            <el-form-item :label="t('shop.installment.form.state')"><el-input v-model="app.addresses[0].state" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.municipality')"><el-input v-model="app.addresses[0].municipality" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.colonia')"><el-input v-model="app.addresses[0].colonia" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.street')"><el-input v-model="app.addresses[0].street" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.exterior')"><el-input v-model="app.addresses[0].numExterior" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.postalCode')"><el-input v-model="app.addresses[0].postalCode" maxlength="5" /></el-form-item>
            <h2>3. {{ t('shop.installment.section.employment') }}</h2>
            <el-form-item :label="t('shop.installment.form.employmentType')"><el-input v-model="app.employments[0].employmentType" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.occupation')"><el-input v-model="app.employments[0].occupation" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.monthlyIncome')"><el-input-number v-model="app.finances[0].amount" :min="1" /></el-form-item>
            <h2>4. {{ t('shop.installment.section.contacts') }} · {{ t('shop.installment.section.bank') }}</h2>
            <el-form-item :label="t('shop.installment.form.contactName')"><el-input v-model="app.contacts[0].firstName" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.contactRelationship')"><el-input v-model="app.contacts[0].relationship" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.contactMobile')"><el-input v-model="app.contacts[0].mobile" /></el-form-item>
            <el-checkbox v-model="app.contacts[0].informed">{{ t('shop.installment.form.contactInformed') }}</el-checkbox>
            <el-form-item :label="t('shop.installment.form.clabe')"><el-input v-model="app.banks[0].clabe" /></el-form-item>
            <el-form-item :label="t('shop.installment.form.bankCode')"><el-input v-model="app.banks[0].bankCode" /></el-form-item>
            <h2>5. {{ t('shop.purchase.credit.sectionDocsAuths') }}</h2>
            <div class="credit-uploads">
              <UploadTile
                :label="t('shop.installment.form.ineFront')"
                :hint="t('shop.purchase.credit.uploadHint')"
                :icon="Postcard"
                :uploaded="!!uploaded.INE_FRONT"
                :busy="!!uploading.INE_FRONT"
                :preview="previews.INE_FRONT"
                :file-name="fileNames.INE_FRONT"
                @select="uploadDoc($event, 'INE_FRONT', 'DOCUMENT_FRONT')"
              />
              <UploadTile
                :label="t('shop.installment.form.ineBack')"
                :hint="t('shop.purchase.credit.uploadHint')"
                :icon="Postcard"
                :uploaded="!!uploaded.INE_BACK"
                :busy="!!uploading.INE_BACK"
                :preview="previews.INE_BACK"
                :file-name="fileNames.INE_BACK"
                @select="uploadDoc($event, 'INE_BACK', 'DOCUMENT_BACK')"
              />
            </div>
            <el-checkbox v-model="consent" class="credit-consent">{{ t('shop.purchase.credit.consent') }}</el-checkbox>
            <el-checkbox v-model="behaviorConsent" class="credit-consent" @change="onBehaviorConsentChange">{{ t('shop.purchase.credit.behaviorConsent') }}</el-checkbox>
            <div class="purchase-credit__actions">
              <el-button class="shop-tap" :loading="saving" :disabled="submitting" @click="saveDraft">{{ t('shop.installment.saveDraft') }}</el-button>
              <el-button class="shop-tap" type="primary" :loading="submitting" :disabled="saving" @click="submit">{{ state?.nextStep === 'SUBMIT' ? t('shop.installment.submit') : t('shop.purchase.credit.saveAndVerify') }}</el-button>
            </div>
          </el-form>
        </section>
      </template>

      <template v-else-if="step === 'IDENTITY'">
        <section class="shop-card">
          <h2>{{ t('shop.installment.verification.title') }}</h2>
          <p>{{ t('shop.purchase.credit.identityHint') }}</p>
          <div class="credit-uploads credit-uploads--single">
            <UploadTile
              :label="t('shop.installment.form.ineFront')"
              :hint="t('shop.purchase.credit.uploadHint')"
              :icon="Postcard"
              :uploaded="!!uploaded.INE_FRONT"
              :busy="!!uploading.INE_FRONT"
              :preview="previews.INE_FRONT"
              :file-name="fileNames.INE_FRONT"
              @select="uploadDoc($event, 'INE_FRONT', 'DOCUMENT_FRONT')"
            />
          </div>
          <el-button class="shop-tap" @click="identity('OCR')">{{ t('shop.purchase.credit.runOcr') }}</el-button>
          <p>
            {{ t('shop.installment.verification.ocr') }}: {{ identityStatus.OCR ? codeLabel('installmentStatus', identityStatus.OCR) : t('shop.installment.verification.notStarted') }};
            {{ t('shop.installment.verification.liveness') }}: {{ identityStatus.LIVENESS ? codeLabel('installmentStatus', identityStatus.LIVENESS) : t('shop.installment.verification.notStarted') }};
            {{ t('shop.installment.verification.faceMatch') }}: {{ identityStatus.FACE_MATCH ? codeLabel('installmentStatus', identityStatus.FACE_MATCH) : t('shop.installment.verification.notStarted') }}
          </p>
          <el-form label-position="top">
            <el-button class="shop-tap" @click="identity('LIVENESS')">{{ t('shop.purchase.credit.submitLiveness') }}</el-button>
            <el-button class="shop-tap" @click="identity('FACE_MATCH')">{{ t('shop.purchase.credit.submitFaceMatch') }}</el-button>
          </el-form>
          <el-button class="shop-tap" @click="load()">{{ t('shop.installment.refresh') }}</el-button>
        </section>
      </template>

      <template v-else-if="step === 'CONFIRM'">
        <section v-if="state?.canSelectPlan" class="shop-card plan-select">
          <h2>{{ t('shop.purchase.credit.selectPlan.title') }}</h2>
          <p class="plan-select__hint">{{ t('shop.purchase.credit.selectPlan.hint') }}</p>
          <dl class="plan-select__summary">
            <div><dt>{{ t('shop.purchase.credit.selectPlan.goodsPrice') }}</dt><dd>{{ formatPrice(goodsPrice) }}</dd></div>
            <div><dt>{{ t('shop.purchase.credit.selectPlan.minDownPayment') }}</dt><dd>{{ formatPrice(minDownPayment) }}</dd></div>
            <div><dt>{{ t('shop.purchase.credit.selectPlan.financedAmount') }}</dt><dd>{{ formatPrice(financedAmount) }}</dd></div>
          </dl>
          <el-form label-position="top" @submit.prevent="selectPlan">
            <el-form-item :label="t('shop.purchase.credit.selectPlan.downPayment')">
              <el-input-number v-model="selection.downPayment" :min="minDownPayment" :max="maxDownPayment" :precision="2" :step="1000" />
            </el-form-item>
            <el-form-item :label="t('shop.purchase.credit.selectPlan.term')">
              <el-select v-model="selection.term" class="plan-select__term">
                <el-option
                  v-for="term in termOptions"
                  :key="term"
                  :label="t('shop.installment.plan.months', { n: term })"
                  :value="term"
                />
              </el-select>
            </el-form-item>
            <p v-if="selectionError" class="plan-select__error" role="alert">{{ selectionError }}</p>
            <el-button class="shop-tap" type="primary" :loading="selecting" :disabled="selecting" @click="selectPlan">
              {{ t('shop.purchase.credit.selectPlan.submit') }}
            </el-button>
          </el-form>
        </section>
        <el-alert v-if="state?.planSelectionRequired" type="warning" :title="t('shop.purchase.credit.selectPlan.required')" :closable="false" show-icon />
        <CreditOfferPanel
          :state="state"
          :plan="creditPlan"
          :confirming="confirming"
          :renewing="renewing"
          :loading="loading"
          @confirm="confirmOffer"
          @renew="renewOffer"
          @refresh="load()"
          @back="backToProcess"
        />
      </template>

      <template v-else-if="step === 'SIGN'">
        <section class="shop-card">
          <h2>{{ t('shop.installment.contract.title') }}</h2>
          <p>{{ t('shop.purchase.credit.contractMeta', { id: state?.contractId || '-', version: state?.contractVersion || '-' }) }}</p>
          <p v-if="state?.plan?.signBefore || state?.plan?.expireAt">
            {{ t('shop.purchase.credit.signExpires') }}: {{ formatDateTime(state.plan.signBefore || state.plan.expireAt) }}
          </p>
          <div class="credit-contract-reader">
            <h3>{{ t('shop.purchase.credit.contractReader.title') }}</h3>
            <el-skeleton v-if="contractLoading" :rows="8" animated />
            <iframe
              v-else-if="contractDocument"
              ref="contractFrame"
              class="credit-contract-reader__frame"
              :title="t('shop.purchase.credit.contractReader.title')"
              :srcdoc="contractDocument.htmlContent"
              sandbox="allow-same-origin"
              @load="onContractFrameLoad"
            />
            <el-alert
              v-else
              type="error"
              :title="contractError || t('shop.purchase.credit.contractReader.loadFailed')"
              :closable="false"
              show-icon
            />
            <p class="credit-contract-reader__status" :class="{ 'is-complete': contractReadComplete }" role="status">
              {{ contractReadComplete ? t('shop.purchase.credit.contractReader.completed') : t('shop.purchase.credit.contractReader.hint') }}
            </p>
          </div>
          <div class="credit-uploads credit-uploads--single">
            <UploadTile
              :label="t('shop.installment.contract.selectSignature')"
              :hint="contractReadComplete ? t('shop.purchase.credit.uploadHint') : t('shop.purchase.credit.contractReader.uploadLocked')"
              :icon="EditPen"
              :uploaded="!!signature"
              :busy="!!uploading.SIGNATURE"
              :disabled="!contractReadComplete"
              :preview="previews.SIGNATURE"
              :file-name="fileNames.SIGNATURE"
              @select="uploadSignature"
            />
          </div>
          <el-button class="shop-tap" type="primary" :disabled="!canSign" @click="sign">{{ t('shop.purchase.credit.signWithEvidence') }}</el-button>
        </section>
      </template>

      <template v-else-if="step === 'PAY'">
        <section class="shop-card">
          <h2>{{ t('shop.installment.payment.downPaymentTitle') }}</h2>
          <el-button class="shop-tap" type="primary" @click="pay">{{ t('shop.installment.payment.createDownPayment') }}</el-button>
          <p v-if="payment">{{ t('shop.installment.payment.paymentNo') }}: {{ payment.paymentNo }} · {{ codeLabel('installmentPaymentStatus', payment.status) }}</p>
          <el-button v-if="payment" class="shop-tap" @click="recoverPayment">{{ t('shop.purchase.credit.recoverPayment') }}</el-button>
        </section>
      </template>

      <template v-else-if="step === 'DELIVERY'">
        <section class="shop-card">
          <h2>{{ t('shop.purchase.credit.paymentSuccess') }}</h2>
          <p>{{ deliveryProgressText }}</p>
          <el-button class="shop-tap" :loading="loading" @click="load()">{{ t('shop.installment.refresh') }}</el-button>
          <el-button class="shop-tap" type="primary" @click="backToProcess">{{ t('shop.purchase.credit.back') }}</el-button>
        </section>
        <section class="shop-card">
          <h2>{{ t('shop.purchase.credit.vehicleEvidence.title') }}</h2>
          <p class="shop-muted">{{ t('shop.purchase.credit.vehicleEvidence.hint') }}</p>
          <div class="credit-uploads">
            <UploadTile
              v-for="code in vehicleEvidenceCodes"
              :key="code"
              :label="vehicleEvidenceLabel(code)"
              :hint="t('shop.installment.upload.hint')"
              :icon="Camera"
              :uploaded="!!vehicleEvidence.images[code]"
              :busy="!!uploading[code]"
              :preview="previews[code]"
              :file-name="fileNames[code]"
              @select="uploadVehicleEvidence($event, code)"
            />
          </div>
          <p v-if="vehicleEvidenceError" class="store-error" role="alert">{{ vehicleEvidenceError }}</p>
          <p v-if="vehicleEvidenceMissingText" class="vehicle-evidence__missing" role="status">{{ vehicleEvidenceMissingText }}</p>
          <p v-else class="store-success">{{ t('shop.purchase.credit.vehicleEvidence.complete') }}</p>
        </section>
      </template>

      <template v-else-if="step === 'RESULT'">
        <CreditResultPanel
          :state="state"
          :loading="loading"
          :renewing="renewing"
          @refresh="load()"
          @renew="renewOffer"
          @back="backToProcess"
        />
      </template>

      <template v-else>
        <section class="shop-card">
          <h2>{{ state?.nextStep ? codeLabel('purchaseCreditNextStep', state.nextStep) : t('shop.purchase.credit.waiting') }}</h2>
          <p v-if="!state?.latestVersion">{{ t('shop.purchase.credit.draftPending') }}</p>
          <el-button class="shop-tap" @click="load()">{{ t('shop.installment.refresh') }}</el-button>
        </section>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus';
import { EditPen, Postcard, Camera } from '@element-plus/icons-vue';
import { useI18n } from 'vue-i18n';
import UploadTile from '../components/UploadTile.vue';
import CreditOfferPanel from '../components/CreditOfferPanel.vue';
import CreditResultPanel from '../components/CreditResultPanel.vue';
import InstallmentProgress from '@/shop/installment/components/InstallmentProgress.vue';
import { createEmptyApplication, buildSubmitPayload, restoreInstallmentApplication } from '@/shop/installment/model';
import { validateInstallmentApplication } from '@/shop/installment/validation';
import { startInstallmentDownPayment, uploadInstallmentFile, startInstallmentIdentity, getInstallmentIdentity, recoverInstallmentPayment, getInstallmentJourney, getInstallmentContractContent } from '@/shop/installment/api';
import { InstallmentImageError, prepareInstallmentImage } from '@/shop/installment/media';
import { canonicalInstallmentPath } from '@/shop/installment/routing';
import type { InstallmentContractContent, InstallmentJourney } from '@/shop/installment/types';
import { useShopLabels } from '@/shop/composables/useShopLabels';
import * as purchaseApi from '../api';
import { canConfirmCreditOffer, creditTermOptions, normalizeCreditPlan, preferredCreditTerm } from '../credit-presentation';
import type { CreditGrantState, VehicleEvidence } from '../types';
import { collectShopDeviceInfo } from '@/shop/utils/deviceSignals';
import { createBehaviorTracker, fieldCodeFromTarget } from '@/shop/utils/behaviorTracker';
import { formatDateTime, formatPrice } from '@/shop/utils/format';

const { t, te } = useI18n();
const { codeLabel } = useShopLabels();
const route = useRoute();
const router = useRouter();
const processNo = typeof route.params.processNo === 'string' ? route.params.processNo : '';
const orderNo = route.params.orderNo as string;
const assistedRoute = computed(() => !processNo);
const initialDevice = collectShopDeviceInfo();
const app = reactive<any>({ ...createEmptyApplication('es'), device: initialDevice });
const behaviorTracker = createBehaviorTracker({ pageCode: 'purchase_credit_form', deviceId: initialDevice.deviceId });
const consent = ref(false);
const behaviorConsent = ref(false);
const behaviorConsentSaved = ref(false);
const state = ref<CreditGrantState | null>(null);
const journey = ref<InstallmentJourney | null>(null);
const contractDocument = ref<InstallmentContractContent | null>(null);
const contractLoading = ref(false);
const contractError = ref('');
const contractReadComplete = ref(false);
const contractFrame = ref<HTMLIFrameElement | null>(null);
let contractFrameCleanup: (() => void) | null = null;
const progress = ref<{ nextAction?: string } | null>(null);
const loading = ref(false);
const saving = ref(false);
const submitting = ref(false);
const confirming = ref(false);
const renewing = ref(false);
const selecting = ref(false);
const notFound = ref(false);
const selectionError = ref('');
const selection = reactive({ downPayment: 0, term: 12 });
const message = ref('');
const messageType = ref<'success' | 'warning' | 'error' | 'info'>('info');
const uploaded = reactive<Record<string, any>>({});
const uploading = reactive<Record<string, boolean>>({});
const previews = reactive<Record<string, string>>({});
const fileNames = reactive<Record<string, string>>({});
const signature = ref<any>(null);
const payment = ref<any>(null);
const mode = ref<'FORM' | 'IDENTITY'>('FORM');
const evidence = reactive<Record<string, { ref: string; sha: string }>>({
  LIVENESS: { ref: '', sha: '' }, FACE_MATCH: { ref: '', sha: '' }
});
const vehicleEvidenceCodes = ['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT'] as const;
type VehicleEvidenceCode = (typeof vehicleEvidenceCodes)[number];
const vehicleEvidence = reactive<VehicleEvidence>({ version: 0, images: {}, missingItems: [] });
const vehicleEvidenceError = ref('');
const vehicleSaving = ref(false);
const identityStatus = reactive<Record<string, string>>({});
const creditPlan = computed(() => normalizeCreditPlan(state.value?.plan));
const resultTarget = computed(() => journey.value?.progressStage === 'RESULT'
  ? canonicalInstallmentPath(orderNo, 'COMPLETED')
  : null);
const canSign = computed(() => contractReadComplete.value && !!contractDocument.value?.contentSha256 && !!signature.value);
function numeric(value: unknown, fallback = 0): number {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : fallback;
}
const goodsPrice = computed(() => numeric(state.value?.goodsPrice, 0));
const minDownPayment = computed(() => Math.max(0, numeric(state.value?.minDownPayment, 0)));
const maxDownPayment = computed(() => Math.max(0, goodsPrice.value > 0 ? goodsPrice.value - 0.01 : 0));
const financedAmount = computed(() => Math.max(0, goodsPrice.value - numeric(selection.downPayment, 0)));
const termMin = computed(() => Math.max(1, numeric(state.value?.minTerm, 1)));
const termMax = computed(() => Math.max(termMin.value, numeric(state.value?.maxTerm, Math.max(termMin.value, numeric(creditPlan.value?.term, 12)))));
const termOptions = computed(() => creditTermOptions(termMin.value, termMax.value));
const deliveryProgressText = computed(() => {
  const orderStatus = state.value?.orderStatus;
  if (assistedRoute.value && orderStatus
    && ['DISBURSING', 'LOAN_REJECTED', 'REPAYING', 'COMPLETED'].includes(orderStatus)) {
    return codeLabel('purchaseLoanStatus', orderStatus);
  }
  const action = progress.value?.nextAction;
  if (action === 'WAIT_LOAN_RESULT') return codeLabel('purchaseLoanStatus', 'DISBURSING');
  if (action === 'EXCEPTION_REVIEW') return codeLabel('purchaseLoanStatus', 'LOAN_REJECTED');
  if (action === 'COMPLETED') return codeLabel('purchaseLoanStatus', 'REPAYING');
  return codeLabel('purchaseCreditNextStep', 'DELIVERY');
});
function vehicleEvidenceLabel(code: string): string {
  const key = `shop.purchase.credit.vehicleEvidence.types.${code}`;
  return te(key) ? t(key) : code;
}
const vehicleEvidenceMissingText = computed(() => {
  if (!vehicleEvidence.missingItems.length) return '';
  return t('shop.purchase.credit.vehicleEvidence.missing', {
    items: vehicleEvidence.missingItems.map(code => vehicleEvidenceLabel(code)).join('、')
  });
});
const step = computed(() => {
  if (!state.value) return 'WAIT';
  if (state.value.nextStep === 'FILL_DRAFT' || state.value.profileSaved === false) return 'FORM';
  if (!state.value.latestVersion) return 'WAIT';
  if (state.value.latestVersionStatus === 'DRAFT' || state.value.nextStep === 'SUBMIT') return mode.value;
  if (state.value.nextStep === 'CONFIRM') return 'CONFIRM';
  if (state.value.nextStep === 'SIGN') return 'SIGN';
  if (state.value.nextStep === 'DOWN_PAYMENT') return 'PAY';
  if (state.value.nextStep === 'DELIVERY') return 'DELIVERY';
  if (state.value.nextStep === 'IDENTITY') return 'IDENTITY';
  return 'RESULT';
});
function backToProcess() {
  if (processNo) {
    router.push({ name: 'ShopPurchaseProcess', params: { processNo } });
  } else {
    router.push({ name: 'ShopInstallments' });
  }
}

function claimRequestId(): string {
  const key = `assisted-claim:${orderNo}`;
  const existing = localStorage.getItem(key);
  if (existing) return existing;
  const requestId = purchaseApi.purchaseRequestId('claim');
  localStorage.setItem(key, requestId);
  return requestId;
}

function safeShopPath(path?: string): string | null {
  return path && path.startsWith('/shop/') && !path.startsWith('//') && !path.includes('\\') ? path : null;
}

/** 代客订单办理链接进入时先按登录手机号认领；不匹配的统一展示订单不存在。 */
async function ensureClaimed(): Promise<boolean> {
  notFound.value = false;
  try {
    const result = (await purchaseApi.claimAssistedOrder(orderNo, claimRequestId())).data;
    localStorage.removeItem(`assisted-claim:${orderNo}`);
    if (result.payType !== 'INSTALLMENT') {
      const target = safeShopPath(result.nextPath) || `/shop/orders/${encodeURIComponent(orderNo)}`;
      await router.replace(target);
      return false;
    }
    return true;
  } catch (error: any) {
    const text = String(error?.message || '');
    if (error?.status === 404 || /不存在|无权访问|not found/i.test(text)) {
      notFound.value = true;
      return false;
    }
    throw error;
  }
}

function syncSelectionFromOffer(): void {
  const current = state.value;
  if (!current?.canSelectPlan) return;
  const planAmount = numeric(normalizeCreditPlan(current.plan)?.amount, 0);
  const planDown = goodsPrice.value > 0 && planAmount > 0 && planAmount < goodsPrice.value
    ? goodsPrice.value - planAmount : minDownPayment.value;
  selection.downPayment = Math.max(minDownPayment.value, Math.min(maxDownPayment.value, planDown));
  const planTerm = numeric(normalizeCreditPlan(current.plan)?.term, numeric(current.minTerm, 12));
  selection.term = preferredCreditTerm(planTerm || 12, termOptions.value);
}

async function selectPlan(): Promise<void> {
  if (selecting.value || !state.value) return;
  selectionError.value = '';
  const downPayment = Number(selection.downPayment);
  const term = Number(selection.term);
  const price = goodsPrice.value;
  const applyAmount = price - downPayment;
  if (!Number.isFinite(downPayment) || downPayment <= 0) {
    selectionError.value = t('shop.purchase.credit.selectPlan.downPaymentRequired');
    return;
  }
  if (downPayment < minDownPayment.value) {
    selectionError.value = t('shop.purchase.credit.selectPlan.downPaymentInvalid', { min: formatPrice(minDownPayment.value) });
    return;
  }
  if (price > 0 && downPayment >= price) {
    selectionError.value = t('shop.purchase.credit.selectPlan.downPaymentTooHigh');
    return;
  }
  const minApply = state.value.minApplyAmount === undefined || state.value.minApplyAmount === null
    ? null : numeric(state.value.minApplyAmount);
  const maxApply = state.value.maxApplyAmount === undefined || state.value.maxApplyAmount === null
    ? null : numeric(state.value.maxApplyAmount);
  if ((minApply !== null && applyAmount < minApply) || (maxApply !== null && applyAmount > maxApply)) {
    selectionError.value = t('shop.purchase.credit.selectPlan.applyAmountInvalid', {
      min: minApply === null ? '-' : formatPrice(minApply),
      max: maxApply === null ? '-' : formatPrice(maxApply)
    });
    return;
  }
  if (!Number.isInteger(term) || term < termMin.value || term > termMax.value) {
    selectionError.value = t('shop.purchase.credit.selectPlan.termInvalid', { min: termMin.value, max: termMax.value });
    return;
  }
  selecting.value = true;
  const key = `purchase-credit:select:${orderNo}:${downPayment.toFixed(2)}:${term}`;
  try {
    const requestId = localStorage.getItem(key) || purchaseApi.purchaseRequestId('select');
    localStorage.setItem(key, requestId);
    const result = (await purchaseApi.selectCreditOffer(orderNo, { requestId, downPayment, term })).data;
    localStorage.removeItem(key);
    await load();
    showAndToast(result?.reason || t('shop.purchase.credit.selectPlan.selected'), 'success');
  } catch (e: any) {
    showAndToast(t('shop.purchase.credit.selectPlan.failed', { message: e?.message || t('shop.purchase.credit.tryLater') }), 'error');
    scrollToTop();
  } finally {
    selecting.value = false;
  }
}

async function load(options: { restoreDraft?: boolean } = {}) {
  loading.value = true;
  try {
    if (assistedRoute.value) {
      const claimed = await ensureClaimed();
      if (!claimed) return;
    }
    const [creditResponse, journeyResponse] = await Promise.all([
      purchaseApi.getCreditGrantState(orderNo),
      getInstallmentJourney(orderNo).catch(() => null)
    ]);
    const credit = creditResponse.data;
    journey.value = journeyResponse?.data || null;
    if (assistedRoute.value && ['REPAYING', 'COMPLETED'].includes(credit?.orderStatus || '')) {
      await router.replace({ name: 'ShopInstallmentEntry', params: { orderNo } });
      return;
    }
    state.value = credit || null;
    if (state.value?.canSelectPlan) syncSelectionFromOffer();
    if (processNo) {
      const p = (await purchaseApi.getPurchaseProgress(processNo)).data;
      progress.value = p || null;
      if (state.value && p?.creditNextStep) state.value = { ...state.value, nextStep: p.creditNextStep } as CreditGrantState;
    } else {
      progress.value = null;
    }
    if (options.restoreDraft && state.value?.latestVersionStatus === 'DRAFT' && state.value.latestVersion) {
      const draft = (await purchaseApi.getCreditDraft(orderNo)).data;
      if (draft?.application) restoreDraftApplication(draft.application);
    }
    if (state.value?.latestVersionStatus && state.value.latestVersionStatus !== 'DRAFT') clearSubmitRequestId();
    if (state.value?.nextStep === 'SUBMIT' && state.value.latestVersionStatus === 'DRAFT') mode.value = 'FORM';
    if (state.value?.nextStep === 'IDENTITY') await refreshIdentities();
    if (step.value === 'SIGN') await loadContractDocument();
    if (step.value === 'DELIVERY') await loadVehicleEvidence();
    message.value = '';
  } catch (e: any) {
    if (assistedRoute.value && /不存在|无权访问|not found/i.test(String(e?.message || ''))) {
      notFound.value = true;
      return;
    }
    show(t('shop.purchase.credit.loadFailed', { message: e?.message || t('shop.purchase.credit.tryLater') }), 'error');
  } finally { loading.value = false; }
}
function restoreDraftApplication(application: Record<string, unknown>) {
  const restored = restoreInstallmentApplication(application, 'es');
  Object.assign(app, restored);
  for (const key of Object.keys(uploaded)) delete uploaded[key];
  for (const document of restored.documents) {
    if (document.evidenceSha256 && document.documentHash) {
      uploaded[document.docType] = {
        evidenceResourceRef: document.fileUrl,
        evidenceSha256: document.evidenceSha256,
        documentHash: document.documentHash
      };
    }
  }
  consent.value = restored.consents.some(item => item.consentType !== 'BEHAVIOR_EVENT');
  behaviorConsent.value = restored.consents.some(item => item.consentType === 'BEHAVIOR_EVENT');
  behaviorConsentSaved.value = behaviorConsent.value;
}
function submitKey() { return `purchase-credit:submit:${orderNo}`; }
function renewKey() {
  return `purchase-credit:renew:${orderNo}:${state.value?.offerId || ''}:${state.value?.offerVersion || ''}`;
}
function renewRequestId() {
  const key = renewKey();
  const existing = localStorage.getItem(key);
  if (existing) return existing;
  const requestId = purchaseApi.purchaseRequestId('renew');
  localStorage.setItem(key, requestId);
  return requestId;
}
function submitPayloadKey() { return `${submitKey()}:payload`; }
function getSubmitRequestId() { return localStorage.getItem(submitKey()) || ''; }
function ensureSubmitRequestId() {
  const existing = getSubmitRequestId();
  if (existing) return existing;
  const requestId = purchaseApi.purchaseRequestId('submit');
  localStorage.setItem(submitKey(), requestId);
  return requestId;
}
function clearSubmitRequestId() {
  localStorage.removeItem(submitKey());
  localStorage.removeItem(submitPayloadKey());
}
function identityKey(type: string) { return `purchase-credit:identity:${orderNo}:${type}`; }
async function refreshIdentities() {
  for (const type of ['OCR', 'LIVENESS', 'FACE_MATCH'] as const) {
    const requestId = localStorage.getItem(identityKey(type));
    if (!requestId) continue;
    try {
      const result = (await getInstallmentIdentity(orderNo, requestId)).data;
      identityStatus[type] = result.status;
      if (result.status === 'PASS' && type === 'LIVENESS' && result.captureResourceRef && result.captureSha256) {
        evidence.FACE_MATCH = { ref: result.captureResourceRef, sha: result.captureSha256 };
      }
    } catch { /* 原请求号失效时保持可重新发起 */ }
  }
}
function show(text: string, type: typeof messageType.value = 'info') { message.value = text; messageType.value = type; }
function showAndToast(text: string, type: typeof messageType.value = 'info') {
  show(text, type);
  if (type === 'error') ElMessage.error(text);
  else if (type === 'warning') ElMessage.warning(text);
  else if (type === 'success') ElMessage.success(text);
  else ElMessage.info(text);
}
function scrollToTop() {
  if (typeof window !== 'undefined') window.scrollTo({ top: 0, behavior: 'smooth' });
}
function fieldLabel(field: string): string {
  const labels: Record<string, string> = {
    'customerInfo.customerName': 'name', 'customerInfo.mobile': 'mobile', 'customerInfo.curp': 'curp',
    'customerInfo.rfc': 'rfc', 'customerInfo.ine': 'ine', 'customerInfo.documentNumber': 'documentNumber',
    'customerInfo.birthday': 'birthday', 'customerInfo.email': 'email',
    'addresses.0.state': 'state', 'addresses.0.municipality': 'municipality', 'addresses.0.colonia': 'colonia',
    'addresses.0.street': 'street', 'addresses.0.numExterior': 'exterior', 'addresses.0.postalCode': 'postalCode',
    'contacts.0.firstName': 'contactName', 'contacts.0.relationship': 'contactRelationship',
    'contacts.0.mobile': 'contactMobile', 'contacts.0.informed': 'contactInformed',
    'banks.0.clabe': 'clabe', 'banks.0.bankCode': 'bankCode',
    'employments.0.employmentType': 'employmentType', 'employments.0.occupation': 'occupation',
    'finances.0.amount': 'monthlyIncome', 'documents.INE_FRONT': 'ineFront', 'documents.INE_BACK': 'ineBack'
  };
  const key = labels[field];
  if (key) return t(`shop.installment.form.${key}`);
  if (field.startsWith('consents')) return t('shop.installment.section.consents');
  return field;
}
function validationErrorMessage(errors: Record<string, string>): string {
  const entries = Object.entries(errors).slice(0, 5).map(([field, code]) => {
    const message = te(`shop.installment.errors.${code}`) ? t(`shop.installment.errors.${code}`) : code;
    return `${fieldLabel(field)}: ${message}`;
  });
  const remaining = Object.keys(errors).length - entries.length;
  return t('shop.purchase.credit.completeFields', {
    errors: `${entries.join('；')}${remaining > 0 ? ` (+${remaining})` : ''}`
  });
}
function cleanDraftValue(value: any): any {
  if (Array.isArray(value)) return value.map(cleanDraftValue);
  if (value && typeof value === 'object') {
    const result: Record<string, any> = {};
    for (const [key, raw] of Object.entries(value)) {
      if (raw === '' || raw === undefined) continue;
      const cleaned = cleanDraftValue(raw);
      if (cleaned !== undefined) result[key] = cleaned;
    }
    return result;
  }
  return value;
}
function setUploadPreview(key: string, file: File) {
  if (previews[key]) URL.revokeObjectURL(previews[key]);
  previews[key] = URL.createObjectURL(file);
  fileNames[key] = file.name;
}
async function uploadDoc(file: File, docType: string, evidenceType: any) {
  uploading[docType] = true;
  try {
    const receipt = (await uploadInstallmentFile(file, orderNo, evidenceType)).data;
    uploaded[docType] = receipt;
    setUploadPreview(docType, file);
    app.documents = [...app.documents.filter((d: any) => d.docType !== docType),
      { docType, fileUrl: receipt.evidenceResourceRef, evidenceSha256: receipt.evidenceSha256, documentHash: receipt.documentHash }];
    showAndToast(t('shop.purchase.credit.fileUploaded'), 'success');
  } catch (e: any) { showAndToast(t('shop.purchase.credit.uploadFailed', { message: e?.message || '' }), 'error'); }
  finally { uploading[docType] = false; }
}
function clearContractFrameListener(): void {
  contractFrameCleanup?.();
  contractFrameCleanup = null;
}

function onContractFrameLoad(): void {
  clearContractFrameListener();
  const frame = contractFrame.value;
  const root = frame?.contentDocument?.scrollingElement;
  const view = frame?.contentWindow;
  if (!root || !view) return;
  const checkReadToEnd = () => {
    if (root.scrollTop + root.clientHeight >= root.scrollHeight - 8) contractReadComplete.value = true;
  };
  view.addEventListener('scroll', checkReadToEnd, { passive: true });
  contractFrameCleanup = () => view.removeEventListener('scroll', checkReadToEnd);
  nextTick(checkReadToEnd);
}

async function loadContractDocument(): Promise<void> {
  clearContractFrameListener();
  contractDocument.value = null;
  contractReadComplete.value = false;
  contractError.value = '';
  const contractId = state.value?.contractId;
  const contractVersion = state.value?.contractVersion;
  if (!contractId || !contractVersion) return;
  contractLoading.value = true;
  try {
    const content = (await getInstallmentContractContent(orderNo, contractId, contractVersion, true)).data;
    if (!content?.htmlContent || !content.contentSha256 || content.contractId !== contractId
      || content.contractVersion !== contractVersion || !/^[a-f0-9]{64}$/i.test(content.contentSha256)) {
      contractError.value = t('shop.purchase.credit.contractReader.loadFailed');
      return;
    }
    contractDocument.value = content;
  } catch {
    contractError.value = t('shop.purchase.credit.contractReader.loadFailed');
  } finally {
    contractLoading.value = false;
  }
}

async function uploadSignature(file: File) {
  if (!contractReadComplete.value || !contractDocument.value?.contentSha256) {
    showAndToast(t('shop.purchase.credit.contractReader.uploadLocked'), 'warning');
    return;
  }
  uploading.SIGNATURE = true;
  try {
    signature.value = (await uploadInstallmentFile(file, orderNo, 'SIGNATURE')).data;
    setUploadPreview('SIGNATURE', file);
    showAndToast(t('shop.purchase.credit.signatureUploaded'), 'success');
  } catch (e: any) { showAndToast(t('shop.purchase.credit.uploadFailedShort'), 'error'); }
  finally { uploading.SIGNATURE = false; }
}
async function loadVehicleEvidence() {
  vehicleEvidenceError.value = '';
  try {
    const current = (await purchaseApi.getVehicleEvidence(orderNo)).data;
    vehicleEvidence.version = current?.version || 0;
    vehicleEvidence.images = { ...current?.images };
    vehicleEvidence.missingItems = [...(current?.missingItems || [])];
  } catch (e: any) {
    vehicleEvidence.missingItems = [...vehicleEvidenceCodes];
    vehicleEvidenceError.value = t('shop.purchase.credit.vehicleEvidence.loadFailed', {
      message: e?.message || t('shop.purchase.credit.tryLater')
    });
  }
}
async function uploadVehicleEvidence(file: File, code: VehicleEvidenceCode) {
  if (vehicleSaving.value) return;
  vehicleSaving.value = true;
  uploading[code] = true;
  vehicleEvidenceError.value = '';
  try {
    const prepared = await prepareInstallmentImage(file);
    const receipt = (await uploadInstallmentFile(prepared.file, orderNo, code)).data;
    setUploadPreview(code, prepared.file);
    const latest = (await purchaseApi.saveVehicleEvidence(orderNo, {
      expectedVersion: vehicleEvidence.version,
      images: { [code]: receipt.evidenceResourceRef }
    })).data;
    vehicleEvidence.version = latest?.version || vehicleEvidence.version;
    vehicleEvidence.images = { ...latest?.images, [code]: receipt.evidenceResourceRef };
    vehicleEvidence.missingItems = [...(latest?.missingItems || [])];
    showAndToast(t('shop.purchase.credit.vehicleEvidence.uploaded'), 'success');
  } catch (e: any) {
    const imageKey = e instanceof InstallmentImageError ? `shop.installment.errors.${e.code}` : '';
    const message = imageKey && te(imageKey)
      ? t(imageKey)
      : e?.message || t('shop.purchase.credit.tryLater');
    vehicleEvidenceError.value = t('shop.purchase.credit.vehicleEvidence.uploadFailed', { message });
    showAndToast(vehicleEvidenceError.value, 'error');
  } finally {
    uploading[code] = false;
    vehicleSaving.value = false;
  }
}
function prepare() {
  ensureDevice();
  syncSubmittedConsent(!!getSubmitRequestId());
  if (!consent.value) {
    showAndToast(t('shop.installment.errors.CONSENT_REQUIRED'), 'error');
    scrollToTop();
    return false;
  }
  const errors = validateInstallmentApplication(app);
  if (Object.keys(errors).length) {
    showAndToast(validationErrorMessage(errors), 'error');
    scrollToTop();
    return false;
  }
  return true;
}
function consentRecord(consentType: string, consentTime: string) {
  return {
    consentType,
    noticeVersion: 'v1',
    consentMethod: 'EXPRESS',
    consentTime,
    evidence: `web-checkbox:v1:${consentTime}`
  };
}
function matchingConsent(consentType: string) {
  return (app.consents || []).find((item: any) => item.consentType === consentType
    && item.noticeVersion && item.consentMethod && item.consentTime && item.evidence);
}
function syncSubmittedConsent(preservePending = false) {
  const consentType = state.value?.requiredConsentType || 'IDENTITY_VERIFICATION';
  const consentTime = new Date().toISOString();
  const identity = consent.value
    ? (preservePending && matchingConsent(consentType) || consentRecord(consentType, consentTime))
    : undefined;
  const behavior = behaviorConsent.value
    ? (preservePending && matchingConsent('BEHAVIOR_EVENT') || consentRecord('BEHAVIOR_EVENT', consentTime))
    : undefined;
  app.consents = [identity, behavior].filter(Boolean);
}
function ensureDevice() {
  if (!app.device?.deviceId) app.device = collectShopDeviceInfo();
  return app.device;
}
function onBehaviorConsentChange() {
  behaviorConsentSaved.value = false;
}
function onFieldChange(event: Event) {
  const fieldCode = fieldCodeFromTarget(event.target);
  if (fieldCode) behaviorTracker.recordFieldChange(fieldCode);
}
function onClipboard() {
  behaviorTracker.recordCopyPaste();
}
async function uploadBehaviorEvents() {
  if (!behaviorConsent.value) return;
  try {
    const batch = behaviorTracker.takeBatch();
    if (!batch.events.length) return;
    await purchaseApi.reportCreditBehaviorEvents(orderNo, {
      ...batch,
      ...(app.device?.deviceId ? { deviceId: app.device.deviceId } : {})
    });
  } catch {
    // 行为采集关闭、授权未保存或网络异常时静默降级，不展示成功也不阻断提交。
  }
}
async function ensureBehaviorConsentPersisted() {
  if (!behaviorConsent.value || behaviorConsentSaved.value) return;
  try {
    syncSubmittedConsent(!!getSubmitRequestId());
    await purchaseApi.saveCreditDraft(orderNo, {
      requestId: purchaseApi.purchaseRequestId('consent'),
      application: cleanDraftValue(buildSubmitPayload(app, 'consent'))
    });
    behaviorConsentSaved.value = true;
  } catch {
    behaviorConsentSaved.value = false;
  }
}
async function saveDraft() {
  if (saving.value || submitting.value) return;
  saving.value = true;
  try {
    syncSubmittedConsent();
    const errors = validateInstallmentApplication(app);
    const firstDraft = state.value?.nextStep === 'FILL_DRAFT' || state.value?.profileSaved === false;
    if (firstDraft && Object.keys(errors).length) {
      showAndToast(validationErrorMessage(errors), 'error');
      scrollToTop();
      return;
    }
    const payload = cleanDraftValue(buildSubmitPayload(app, 'draft'));
    await purchaseApi.saveCreditDraft(orderNo, { requestId: purchaseApi.purchaseRequestId('draft'), application: payload });
    behaviorConsentSaved.value = behaviorConsent.value;
    await uploadBehaviorEvents();
    clearSubmitRequestId();
    if (firstDraft) {
      await load();
      showAndToast(t('shop.purchase.credit.draftSavedHint'), 'success');
      mode.value = 'IDENTITY';
      await refreshIdentities();
      return;
    }
    if (Object.keys(errors).length) {
      showAndToast(t('shop.purchase.credit.draftSavedPartial'), 'success');
      return;
    }
    showAndToast(t('shop.purchase.credit.draftSavedHint'), 'success');
    mode.value = 'IDENTITY';
    await refreshIdentities();
  } catch (e: any) {
    showAndToast(t('shop.purchase.credit.saveFailed', { message: e?.message || t('shop.purchase.credit.tryLater') }), 'error');
    scrollToTop();
  } finally {
    saving.value = false;
  }
}
async function submit() {
  if (saving.value || submitting.value) return;
  if (!prepare()) return;
  // 未完成身份验证时，服务端会拒绝冻结版本；先保存完整草稿并引导到身份验证步骤。
  if (state.value?.nextStep !== 'SUBMIT') {
    await saveDraft();
    return;
  }
  submitting.value = true;
  try {
    await ensureBehaviorConsentPersisted();
    if (behaviorConsent.value && behaviorConsentSaved.value) await uploadBehaviorEvents();
    const pendingId = getSubmitRequestId();
    let requestId = ensureSubmitRequestId();
    let payload = buildSubmitPayload(app, requestId);
    const pendingPayload = localStorage.getItem(submitPayloadKey());
    if (pendingId && pendingPayload && pendingPayload !== JSON.stringify(payload)) {
      clearSubmitRequestId();
      syncSubmittedConsent();
      requestId = ensureSubmitRequestId();
      payload = buildSubmitPayload(app, requestId);
    }
    localStorage.setItem(submitPayloadKey(), JSON.stringify(payload));
    await purchaseApi.submitCreditApplication(orderNo, { requestId, application: payload });
    clearSubmitRequestId();
    await load();
    showAndToast(t('shop.purchase.credit.submitted'), 'success');
  } catch (e: any) {
    const failure = t('shop.purchase.credit.submitFailed', { message: e?.message || t('shop.purchase.credit.tryLater') });
    await load();
    if (state.value?.latestVersionStatus && state.value.latestVersionStatus !== 'DRAFT') {
      showAndToast(t('shop.purchase.credit.submitted'), 'success');
    } else {
      showAndToast(failure, 'error');
      scrollToTop();
    }
  } finally {
    submitting.value = false;
  }
}
async function identity(type: 'OCR' | 'LIVENESS' | 'FACE_MATCH') {
  try {
    const front = uploaded.INE_FRONT;
    const requestId = localStorage.getItem(identityKey(type)) || purchaseApi.purchaseRequestId('id');
    const payload: any = { verificationType: type, verificationRequestId: requestId };
    if (type === 'OCR') {
      if (!front) return show(t('shop.purchase.credit.uploadFrontFirst'), 'warning');
      Object.assign(payload, { evidenceResourceRef: front.evidenceResourceRef, evidenceSha256: front.evidenceSha256, documentHash: front.documentHash });
    } else {
      const proof = type === 'FACE_MATCH' ? evidence.FACE_MATCH : evidence[type];
      if (proof.ref && proof.sha) {
        Object.assign(payload, { evidenceResourceRef: proof.ref, evidenceSha256: proof.sha });
      }
    }
    localStorage.setItem(identityKey(type), requestId);
    const result = (await startInstallmentIdentity(orderNo, payload)).data;
    identityStatus[type] = result.status;
    if (result.actionUrl) window.open(result.actionUrl, '_blank', 'noopener');
    show(t('shop.purchase.credit.identitySubmitted'), 'success');
    await refreshIdentities();
    if (identityStatus.FACE_MATCH === 'PASS') await load();
  } catch (e: any) { show(t('shop.purchase.credit.identityFailed', { message: e?.message || '' }), 'error'); }
}
async function confirmOffer() {
  if (confirming.value || !state.value?.offerId || !state.value?.offerVersion || !canConfirmCreditOffer(state.value, creditPlan.value)) return;
  confirming.value = true;
  try {
    await purchaseApi.confirmCreditOffer(orderNo, { requestId: purchaseApi.purchaseRequestId('offer'), offerId: state.value.offerId, offerVersion: state.value.offerVersion });
    await load();
    showAndToast(t('shop.purchase.credit.offerConfirmed'), 'success');
  } catch (e: any) {
    const failure = t('shop.purchase.credit.confirmFailed', { message: e?.message || '' });
    await load();
    showAndToast(failure, 'error');
  } finally {
    confirming.value = false;
  }
}
async function renewOffer() {
  if (renewing.value || !state.value?.offerId || !state.value?.offerVersion || state.value.canRenew !== true) return;
  renewing.value = true;
  const key = renewKey();
  try {
    await purchaseApi.renewCreditOffer(orderNo, {
      requestId: renewRequestId(),
      offerId: state.value.offerId,
      offerVersion: state.value.offerVersion
    });
    localStorage.removeItem(key);
    await load();
    showAndToast(t('shop.purchase.credit.offer.renewed'), 'success');
  } catch (e: any) {
    await load();
    showAndToast(t('shop.purchase.credit.offer.renewFailed', { message: e?.message || '' }), 'error');
  } finally {
    renewing.value = false;
  }
}
async function sign() {
  if (!signature.value || !state.value?.offerId || !state.value?.offerVersion || !state.value?.contractId || !state.value?.contractVersion) return show(t('shop.purchase.credit.uploadSignatureFirst'), 'warning');
  if (!contractReadComplete.value || !contractDocument.value?.contentSha256) return show(t('shop.purchase.credit.contractReader.signLocked'), 'warning');
  try {
    await purchaseApi.signCreditOffer(orderNo, { requestId: purchaseApi.purchaseRequestId('sign'), offerId: state.value.offerId, offerVersion: state.value.offerVersion, contractId: state.value.contractId, contractVersion: state.value.contractVersion, evidenceResourceRef: signature.value.evidenceResourceRef, evidenceSha256: signature.value.evidenceSha256, contractReadConfirmed: true, contractContentSha256: contractDocument.value.contentSha256 });
    show(t('shop.purchase.credit.signed'), 'success'); await load();
  } catch (e: any) { show(t('shop.purchase.credit.signFailed', { message: e?.message || '' }), 'error'); }
}
async function pay() {
  try {
    payment.value = (await startInstallmentDownPayment(orderNo, { requestId: purchaseApi.purchaseRequestId('down'), channel: 'PAY_PAGE' })).data;
    if (payment.value?.status === 'SUCCESS') {
      await handleDownPaymentSuccess();
      return;
    }
    show(t('shop.purchase.credit.paymentStarted'), 'info');
  } catch (e: any) { show(t('shop.purchase.credit.paymentStartFailed', { message: e?.message || '' }), 'error'); }
}
async function recoverPayment() {
  if (!payment.value?.paymentNo) return;
  try {
    payment.value = (await recoverInstallmentPayment(orderNo, payment.value.paymentNo)).data;
    if (payment.value?.status === 'SUCCESS') await handleDownPaymentSuccess();
  } catch { show(t('shop.purchase.credit.recoverFailed'), 'error'); }
}
async function handleDownPaymentSuccess() {
  await load();
  showAndToast(t('shop.purchase.credit.paymentSuccess'), 'success');
  if (state.value?.nextStep === 'DELIVERY') backToProcess();
}
onMounted(() => load({ restoreDraft: true }));
onBeforeUnmount(() => {
  clearContractFrameListener();
  Object.values(previews).forEach(url => URL.revokeObjectURL(url));
});
</script>

<style lang="scss" scoped>
.purchase-credit { padding-top: 12px; }
.purchase-credit__body { display: grid; gap: 14px; }
.purchase-credit .shop-card { padding: 16px; background: var(--shop-color-card); border-radius: 12px; }
.purchase-credit__actions { display: flex; gap: 10px; margin-top: 16px; }
.credit-contract-reader { margin: 14px 0 18px; }
.credit-contract-reader h3 { margin: 0 0 8px; font-size: 17px; }
.credit-contract-reader__frame { display: block; width: 100%; height: 460px; border: 1px solid var(--shop-color-border); border-radius: 10px; background: #fff; }
.credit-contract-reader__status { margin: 8px 0 0; color: var(--shop-color-text-sub); font-size: 13px; }
.credit-contract-reader__status.is-complete { color: var(--shop-color-success); font-weight: 600; }
.credit-uploads { display: grid; grid-template-columns: repeat(auto-fit, minmax(140px, 1fr)); gap: 12px; margin-bottom: 14px; }
.credit-uploads--single { grid-template-columns: minmax(0, 1fr); }
.credit-consent { height: auto; align-items: flex-start; white-space: normal; }
.credit-consent :deep(.el-checkbox__input) { margin-top: 2px; }
.credit-consent :deep(.el-checkbox__label) { line-height: 1.5; white-space: normal; }
.shop-tap { min-height: 44px; }
.plan-select { display: grid; gap: 10px; }
.plan-select h2 { margin: 0; font-size: 18px; }
.plan-select__hint { margin: 0; color: var(--shop-color-text-sub); line-height: 1.5; }
.plan-select__term { width: 100%; }
.plan-select__summary { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; margin: 0; }
.plan-select__summary > div { min-width: 0; padding: 10px; border: 1px solid var(--shop-color-border); border-radius: 10px; background: #fafbfc; }
.plan-select__summary dt { color: var(--shop-color-text-sub); font-size: 12px; }
.plan-select__summary dd { margin: 4px 0 0; font-weight: 700; color: var(--shop-color-brand); overflow-wrap: anywhere; }
.plan-select__error { margin: 0 0 8px; color: var(--shop-color-promo); }
.vehicle-evidence__missing { margin: 8px 0 0; color: var(--shop-color-promo); font-size: 13px; }
@media (max-width: 480px) { .plan-select__summary { grid-template-columns: minmax(0, 1fr); } }
</style>
