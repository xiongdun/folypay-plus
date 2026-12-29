<template>
  <div class="shop-page purchase-credit" @change="onFieldChange" @copy="onClipboard" @paste="onClipboard">
    <div class="shop-container purchase-credit__body">
      <h1>{{ t('shop.purchase.credit.title') }}</h1>
      <section v-if="journey" class="shop-card purchase-credit__progress" :aria-label="t('shop.installment.title')">
        <InstallmentProgress
          :current-stage="displayProgressStage"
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
              <el-button class="shop-tap" type="primary" :loading="saving" :disabled="submitting" @click="saveAndStartIdentity">{{ t('shop.purchase.credit.saveAndVerify') }}</el-button>
            </div>
          </el-form>
        </section>
      </template>

      <template v-else-if="step === 'IDENTITY'">
        <section class="shop-card credit-identity">
          <div class="credit-identity__heading">
            <div><h2>{{ t('shop.installment.verification.title') }}</h2><p>{{ t('shop.purchase.credit.identityHint') }}</p></div>
            <el-button class="shop-tap" plain :loading="loading" @click="refreshIdentityState">{{ t('shop.installment.refresh') }}</el-button>
          </div>
          <div class="credit-identity__flow">
            <article class="identity-step" :class="{ 'is-complete': canRunOcr || identityConfirmation, 'is-active': step === 'IDENTITY' && !identityConfirmation && !identityPassed('OCR') }">
              <header><span>1</span><h3>{{ t('shop.purchase.credit.identityFlow.documentTitle') }}</h3></header>
              <p>{{ t('shop.purchase.credit.identityFlow.documentHint') }}</p>
              <div class="credit-uploads credit-identity__uploads">
                <UploadTile :label="t('shop.installment.form.ineFront')" :hint="t('shop.purchase.credit.uploadHint')" :icon="Postcard" :uploaded="!!uploaded.INE_FRONT" :busy="!!uploading.INE_FRONT" :preview="previews.INE_FRONT" :file-name="fileNames.INE_FRONT" @select="uploadDoc($event, 'INE_FRONT', 'DOCUMENT_FRONT')" />
                <UploadTile :label="t('shop.installment.form.ineBack')" :hint="t('shop.purchase.credit.uploadHint')" :icon="Postcard" :uploaded="!!uploaded.INE_BACK" :busy="!!uploading.INE_BACK" :preview="previews.INE_BACK" :file-name="fileNames.INE_BACK" @select="uploadDoc($event, 'INE_BACK', 'DOCUMENT_BACK')" />
              </div>
            </article>

            <article class="identity-step" :class="identityStepClass('OCR', canRunOcr || identityConfirmation)">
              <header><span>2</span><h3>{{ t('shop.purchase.credit.identityFlow.ocrTitle') }}</h3><b>{{ verificationText('OCR') }}</b></header>
              <p>{{ canRunOcr || identityConfirmation ? t('shop.purchase.credit.identityFlow.ocrHint') : t('shop.purchase.credit.identityFlow.documentsRequired') }}</p>
              <el-button v-if="!identityPassed('OCR')" type="primary" class="shop-tap" :loading="!!identityPending.OCR" :disabled="!canRunOcr || !!identityPending.OCR" @click="identity('OCR')">{{ t('shop.purchase.credit.identityFlow.runOcr') }}</el-button>
              <dl v-if="identityRecords.OCR?.ocrFields?.length" class="identity-ocr-result">
                <div v-for="field in identityRecords.OCR.ocrFields" :key="field.fieldName"><dt>{{ identityFieldLabel(field.fieldName) }}</dt><dd>{{ field.fieldValue }}</dd></div>
              </dl>
            </article>

            <article class="identity-step" :class="identityStepClass('LIVENESS', identityPassed('OCR'))">
              <header><span>3</span><h3>{{ t('shop.purchase.credit.identityFlow.livenessTitle') }}</h3><b>{{ verificationText('LIVENESS') }}</b></header>
              <p>{{ identityPassed('OCR') ? t('shop.purchase.credit.identityFlow.livenessHint') : t('shop.purchase.credit.identityFlow.ocrRequired') }}</p>
              <el-button v-if="!identityPassed('LIVENESS')" type="primary" class="shop-tap" :disabled="!identityPassed('OCR') || !!identityPending.LIVENESS" @click="openLiveness">{{ t('shop.purchase.credit.identityFlow.startLiveness') }}</el-button>
            </article>

            <article class="identity-step" :class="identityStepClass('FACE_MATCH', identityPassed('LIVENESS'))">
              <header><span>4</span><h3>{{ t('shop.purchase.credit.identityFlow.faceTitle') }}</h3><b>{{ verificationText('FACE_MATCH') }}</b></header>
              <p>{{ identityPassed('LIVENESS') ? t('shop.purchase.credit.identityFlow.faceHint') : t('shop.purchase.credit.identityFlow.livenessRequired') }}</p>
              <el-button v-if="!identityPassed('FACE_MATCH')" type="primary" class="shop-tap" :disabled="!identityPassed('LIVENESS') || !!identityPending.FACE_MATCH" @click="openFaceMatch">{{ t('shop.purchase.credit.identityFlow.startFaceMatch') }}</el-button>
            </article>
          </div>

          <div v-if="identityConfirmation" class="credit-identity-confirm" role="status">
            <span class="credit-identity-confirm__mark" aria-hidden="true">✓</span>
            <div>
              <h3>{{ t('shop.purchase.credit.identityConfirm.title') }}</h3>
              <p>{{ t('shop.purchase.credit.identityConfirm.hint') }}</p>
            </div>
            <el-button
              type="primary"
              class="shop-tap credit-identity-confirm__action"
              :loading="submitting"
              :disabled="saving"
              @click="confirmFormalSubmit"
            >
              {{ t('shop.purchase.credit.identityConfirm.action') }}
            </el-button>
          </div>
        </section>

        <el-dialog v-model="livenessDialog" :title="t('shop.purchase.credit.identityFlow.livenessDialogTitle')" width="min(460px, 92vw)" append-to-body>
          <div class="identity-capture" :class="{ 'is-scanning': captureBusy }">
            <div class="identity-capture__frame"><div class="identity-capture__face"><Camera /></div><i /></div>
            <strong>{{ captureBusy ? t('shop.purchase.credit.identityFlow.capturing') : t('shop.purchase.credit.identityFlow.captureReady') }}</strong>
            <p>{{ t('shop.purchase.credit.identityFlow.captureHint') }}</p>
          </div>
          <template #footer><el-button class="shop-tap" :disabled="captureBusy" @click="livenessDialog = false">{{ t('shop.common.cancel') }}</el-button><el-button type="primary" class="shop-tap" :loading="captureBusy" @click="captureLiveness">{{ t('shop.purchase.credit.identityFlow.captureAction') }}</el-button></template>
        </el-dialog>

        <el-dialog v-model="faceDialog" :title="t('shop.purchase.credit.identityFlow.faceDialogTitle')" width="min(560px, 94vw)" append-to-body>
          <div class="identity-compare" :class="{ 'is-comparing': compareBusy }">
            <figure><img v-if="previews.INE_FRONT" :src="previews.INE_FRONT" alt="" /><Postcard v-else /><figcaption>{{ t('shop.purchase.credit.identityFlow.idPhoto') }}</figcaption></figure>
            <div class="identity-compare__link"><i /><span>{{ compareBusy ? t('shop.purchase.credit.identityFlow.comparing') : t('shop.purchase.credit.identityFlow.readyCompare') }}</span></div>
            <figure><div class="identity-capture__face"><Camera /></div><figcaption>{{ t('shop.purchase.credit.identityFlow.liveFace') }}</figcaption></figure>
          </div>
          <p class="identity-compare__hint">{{ t('shop.purchase.credit.identityFlow.compareHint') }}</p>
          <template #footer><el-button class="shop-tap" :disabled="compareBusy" @click="faceDialog = false">{{ t('shop.common.cancel') }}</el-button><el-button type="primary" class="shop-tap" :loading="compareBusy" @click="compareFace">{{ t('shop.purchase.credit.identityFlow.compareAction') }}</el-button></template>
        </el-dialog>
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
import type { InstallmentContractContent, InstallmentJourney, InstallmentVerification } from '@/shop/installment/types';
import { useShopLabels } from '@/shop/composables/useShopLabels';
import * as purchaseApi from '../api';
import { canConfirmCreditOffer, creditPageStage, creditTermOptions, isCreditIdentityConfirmation, normalizeCreditPlan, preferredCreditTerm } from '../credit-presentation';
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
const evidence = reactive<Record<string, { ref: string; sha: string }>>({
  LIVENESS: { ref: '', sha: '' }, FACE_MATCH: { ref: '', sha: '' }
});
const vehicleEvidenceCodes = ['STAMP', 'FRONT', 'REAR', 'LEFT', 'RIGHT'] as const;
type VehicleEvidenceCode = (typeof vehicleEvidenceCodes)[number];
const vehicleEvidence = reactive<VehicleEvidence>({ version: 0, images: {}, missingItems: [] });
const vehicleEvidenceError = ref('');
const vehicleSaving = ref(false);
const identityStatus = reactive<Record<string, string>>({});
const identityPending = reactive<Record<string, boolean>>({});
const identityRecords = reactive<Record<string, InstallmentVerification | undefined>>({});
const livenessDialog = ref(false);
const faceDialog = ref(false);
const captureBusy = ref(false);
const compareBusy = ref(false);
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
const step = computed(() => creditPageStage(state.value));
const identityConfirmation = computed(() => isCreditIdentityConfirmation(state.value));
const displayProgressStage = computed(() => {
  if (step.value === 'FORM') return 'DRAFT' as const;
  if (step.value === 'IDENTITY') return 'IDENTITY' as const;
  return journey.value?.progressStage ?? journey.value?.currentStep;
});
const canRunOcr = computed(() => !!uploaded.INE_FRONT && !!uploaded.INE_BACK);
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
    if (step.value === 'IDENTITY') await refreshIdentities();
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
      identityRecords[type] = result;
      identityStatus[type] = result.status;
      if (result.status === 'PASS' && type === 'LIVENESS' && result.captureResourceRef && result.captureSha256) {
        evidence.FACE_MATCH = { ref: result.captureResourceRef, sha: result.captureSha256 };
      }
    } catch { /* 原请求号失效时保持可重新发起 */ }
  }
}
function identityPassed(type: 'OCR' | 'LIVENESS' | 'FACE_MATCH'): boolean {
  return identityConfirmation.value || identityStatus[type] === 'PASS';
}
function verificationText(type: 'OCR' | 'LIVENESS' | 'FACE_MATCH'): string {
  const status = identityPassed(type) ? 'PASS' : identityStatus[type];
  return status ? codeLabel('installmentStatus', status) : t('shop.installment.verification.notStarted');
}
function identityStepClass(type: 'OCR' | 'LIVENESS' | 'FACE_MATCH', unlocked: boolean) {
  const passed = identityPassed(type);
  return {
    'is-complete': passed,
    'is-active': unlocked && !passed,
    'is-locked': !unlocked && !passed
  };
}
function identityFieldLabel(fieldName: string): string {
  const key = `shop.purchase.credit.identityFlow.fields.${fieldName}`;
  return te(key) ? t(key) : fieldName;
}
function resetIdentityProgress(): void {
  for (const type of ['OCR', 'LIVENESS', 'FACE_MATCH'] as const) {
    delete identityStatus[type];
    delete identityRecords[type];
    identityPending[type] = false;
    localStorage.removeItem(identityKey(type));
  }
  evidence.LIVENESS = { ref: '', sha: '' };
  evidence.FACE_MATCH = { ref: '', sha: '' };
}
async function refreshIdentityState(): Promise<void> {
  await load();
  if (step.value === 'IDENTITY') await refreshIdentities();
}
function openLiveness(): void {
  if (identityStatus.OCR !== 'PASS') return showAndToast(t('shop.purchase.credit.identityFlow.ocrRequired'), 'warning');
  livenessDialog.value = true;
}
function openFaceMatch(): void {
  if (identityStatus.LIVENESS !== 'PASS') return showAndToast(t('shop.purchase.credit.identityFlow.livenessRequired'), 'warning');
  faceDialog.value = true;
}
function wait(ms: number): Promise<void> {
  return new Promise(resolve => setTimeout(resolve, ms));
}
async function captureLiveness(): Promise<void> {
  if (captureBusy.value) return;
  captureBusy.value = true;
  try {
    await wait(900);
    const passed = await identity('LIVENESS');
    if (passed) livenessDialog.value = false;
  } finally { captureBusy.value = false; }
}
async function compareFace(): Promise<void> {
  if (compareBusy.value) return;
  compareBusy.value = true;
  try {
    await wait(900);
    const passed = await identity('FACE_MATCH');
    if (passed) faceDialog.value = false;
  } finally { compareBusy.value = false; }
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
    if (docType === 'INE_FRONT') resetIdentityProgress();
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
      await refreshIdentities();
      return;
    }
    if (Object.keys(errors).length) {
      showAndToast(t('shop.purchase.credit.draftSavedPartial'), 'success');
      return;
    }
    showAndToast(t('shop.purchase.credit.draftSavedHint'), 'success');
    await refreshIdentities();
  } catch (e: any) {
    showAndToast(t('shop.purchase.credit.saveFailed', { message: e?.message || t('shop.purchase.credit.tryLater') }), 'error');
    scrollToTop();
  } finally {
    saving.value = false;
  }
}
async function saveAndStartIdentity() {
  if (saving.value || submitting.value) return;
  if (!prepare()) return;
  await saveDraft();
}
async function confirmFormalSubmit() {
  if (saving.value || submitting.value) return;
  if (!identityConfirmation.value) return;
  if (!prepare()) return;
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
async function identity(type: 'OCR' | 'LIVENESS' | 'FACE_MATCH'): Promise<boolean> {
  if (identityPending[type]) return false;
  if (type === 'OCR' && !canRunOcr.value) {
    showAndToast(t('shop.purchase.credit.identityFlow.documentsRequired'), 'warning');
    return false;
  }
  if (type === 'LIVENESS' && identityStatus.OCR !== 'PASS') {
    showAndToast(t('shop.purchase.credit.identityFlow.ocrRequired'), 'warning');
    return false;
  }
  if (type === 'FACE_MATCH' && identityStatus.LIVENESS !== 'PASS') {
    showAndToast(t('shop.purchase.credit.identityFlow.livenessRequired'), 'warning');
    return false;
  }
  identityPending[type] = true;
  identityStatus[type] = 'PROCESSING';
  delete identityRecords[type];
  try {
    const front = uploaded.INE_FRONT;
    const requestId = localStorage.getItem(identityKey(type)) || purchaseApi.purchaseRequestId('id');
    const payload: any = { verificationType: type, verificationRequestId: requestId };
    if (type === 'OCR') {
      if (!front) {
        show(t('shop.purchase.credit.uploadFrontFirst'), 'warning');
        return false;
      }
      Object.assign(payload, { evidenceResourceRef: front.evidenceResourceRef, evidenceSha256: front.evidenceSha256, documentHash: front.documentHash });
    } else {
      const proof = type === 'FACE_MATCH' ? evidence.FACE_MATCH : evidence[type];
      if (proof.ref && proof.sha) {
        Object.assign(payload, { evidenceResourceRef: proof.ref, evidenceSha256: proof.sha });
      }
    }
    localStorage.setItem(identityKey(type), requestId);
    if (type === 'OCR') await wait(650);
    const result = (await startInstallmentIdentity(orderNo, payload)).data;
    identityRecords[type] = result;
    identityStatus[type] = result.status;
    if (result.actionUrl) window.open(result.actionUrl, '_blank', 'noopener');
    await refreshIdentities();
    if (identityStatus[type] === 'PASS') {
      showAndToast(t(`shop.purchase.credit.identityFlow.${type === 'OCR' ? 'ocrPassed' : type === 'LIVENESS' ? 'livenessPassed' : 'faceMatched'}`), 'success');
      if (type === 'FACE_MATCH') await load();
      return true;
    }
    if (result.actionUrl) showAndToast(t('shop.purchase.credit.identityFlow.externalPending'), 'info');
    else showAndToast(t('shop.purchase.credit.identitySubmitted'), 'info');
    return false;
  } catch (e: any) {
    identityStatus[type] = 'TECHNICAL_FAILURE';
    showAndToast(t('shop.purchase.credit.identityFailed', { message: e?.message || '' }), 'error');
    return false;
  } finally {
    identityPending[type] = false;
  }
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
.credit-identity__heading { display: flex; align-items: flex-start; justify-content: space-between; gap: 14px; }
.credit-identity__heading h2 { margin: 0 0 8px; }
.credit-identity__heading p { margin: 0; color: var(--shop-color-text-sub); line-height: 1.6; }
.credit-identity__flow { display: grid; gap: 12px; margin-top: 16px; }
.identity-step { display: grid; gap: 10px; padding: 16px; border: 1px solid var(--shop-color-border); border-radius: 12px; background: #fff; transition: border-color .2s, box-shadow .2s, opacity .2s; }
.identity-step header { display: flex; align-items: center; gap: 10px; }
.identity-step header > span { display: grid; place-items: center; flex: 0 0 30px; height: 30px; border-radius: 50%; color: var(--shop-color-text-sub); background: var(--shop-color-border); font-weight: 700; }
.identity-step header h3 { flex: 1; margin: 0; font-size: 17px; }
.identity-step header b { color: var(--shop-color-text-sub); font-size: 13px; }
.identity-step > p { margin: 0; color: var(--shop-color-text-sub); line-height: 1.55; }
.identity-step > .el-button { justify-self: start; min-height: 44px; }
.identity-step.is-locked { opacity: .55; background: #f8fafc; }
.identity-step.is-active { border-color: var(--shop-color-brand); box-shadow: 0 0 0 3px rgb(23 92 211 / 8%); }
.identity-step.is-active header > span { color: #fff; background: var(--shop-color-brand); }
.identity-step.is-complete { border-color: #a6d8c4; }
.identity-step.is-complete header > span { color: #fff; background: var(--shop-color-success); }
.identity-step.is-complete header b { color: var(--shop-color-success); }
.credit-identity-confirm { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 14px; margin-top: 16px; padding: 16px; border: 1px solid #a6d8c4; border-radius: 12px; background: #f1fbf6; }
.credit-identity-confirm__mark { display: grid; place-items: center; width: 36px; height: 36px; border-radius: 50%; color: #fff; background: var(--shop-color-success); font-size: 20px; font-weight: 700; }
.credit-identity-confirm h3 { margin: 0 0 6px; font-size: 17px; }
.credit-identity-confirm p { margin: 0; color: var(--shop-color-text-sub); line-height: 1.55; }
.credit-identity-confirm__action { justify-self: end; height: auto; min-height: 44px; padding-top: 10px; padding-bottom: 10px; white-space: normal; }
.credit-identity__uploads { grid-template-columns: repeat(2, minmax(0, 1fr)); margin: 2px 0 0; }
.identity-ocr-result { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; margin: 2px 0 0; }
.identity-ocr-result div { padding: 10px 12px; border-radius: 8px; background: #f4f7fb; }
.identity-ocr-result dt { color: var(--shop-color-text-sub); font-size: 12px; }
.identity-ocr-result dd { margin: 4px 0 0; font-weight: 700; overflow-wrap: anywhere; }
.identity-capture { display: grid; justify-items: center; gap: 12px; padding: 8px 0; text-align: center; }
.identity-capture__frame { position: relative; display: grid; place-items: center; width: 210px; height: 250px; overflow: hidden; border: 3px solid var(--shop-color-brand); border-radius: 48% 48% 42% 42%; background: linear-gradient(155deg, #eaf1ff, #dce6f7); }
.identity-capture__frame i { position: absolute; left: 12px; right: 12px; height: 2px; background: linear-gradient(90deg, transparent, #2e90fa, transparent); box-shadow: 0 0 12px #2e90fa; opacity: 0; }
.identity-capture.is-scanning .identity-capture__frame i { opacity: 1; animation: identity-scan 1.35s ease-in-out infinite; }
.identity-capture__face { display: grid; place-items: center; width: 72px; height: 72px; color: #fff; background: linear-gradient(145deg, #84adff, #175cd3); border-radius: 50%; }
.identity-capture__face svg { width: 34px; height: 34px; }
.identity-capture p { max-width: 340px; margin: 0; color: var(--shop-color-text-sub); line-height: 1.55; }
.identity-compare { display: grid; grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr); align-items: center; gap: 14px; }
.identity-compare figure { display: grid; justify-items: center; gap: 8px; min-width: 0; margin: 0; padding: 14px; border: 1px solid var(--shop-color-border); border-radius: 12px; background: #f8fafc; }
.identity-compare figure > img, .identity-compare figure > svg { width: 96px; height: 108px; object-fit: cover; border-radius: 10px; color: var(--shop-color-brand); }
.identity-compare__link { display: grid; justify-items: center; gap: 6px; max-width: 110px; color: var(--shop-color-text-sub); text-align: center; font-size: 12px; }
.identity-compare__link i { width: 44px; height: 4px; border-radius: 999px; background: var(--shop-color-border); }
.identity-compare.is-comparing .identity-compare__link i { background: var(--shop-color-brand); animation: identity-pulse .8s ease-in-out infinite alternate; }
.identity-compare__hint { margin: 14px 0 0; color: var(--shop-color-text-sub); line-height: 1.55; text-align: center; }
@keyframes identity-scan { from { top: 22px; } to { top: 220px; } }
@keyframes identity-pulse { from { opacity: .35; transform: scaleX(.7); } to { opacity: 1; transform: scaleX(1); } }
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
@media (max-width: 480px) {
  .plan-select__summary { grid-template-columns: minmax(0, 1fr); }
  .credit-identity__heading { flex-direction: column; }
  .credit-identity-confirm { grid-template-columns: auto minmax(0, 1fr); }
  .credit-identity-confirm__action { grid-column: 1 / -1; justify-self: stretch; width: 100%; }
  .credit-identity__uploads, .identity-ocr-result { grid-template-columns: minmax(0, 1fr); }
  .identity-compare { grid-template-columns: minmax(0, 1fr); }
  .identity-compare__link { max-width: none; }
}
</style>
