<template>
  <section class="store-card">
    <div class="store-actions create-heading">
      <div>
        <h1>{{ t('storeWorkbench.order.createTitle') }}</h1>
        <p class="store-muted">{{ session.currentStore?.storeName }} · {{ session.employee?.employeeName }}</p>
      </div>
      <el-button class="store-tap" :loading="workbench.busy" @click="loadCatalog">{{ t('storeWorkbench.action.refresh') }}</el-button>
    </div>

    <div class="store-stepper" :aria-label="t('storeWorkbench.create.steps')">
      <span v-for="(label, index) in stepLabels" :key="label" :aria-current="step === index ? 'step' : undefined">{{ index + 1 }}. {{ t(label) }}</span>
    </div>
    <p v-if="draftRestored" class="store-success" role="status">{{ t('storeWorkbench.create.draftRestored') }}</p>
    <p v-if="errorMessage" class="store-error" role="alert">{{ errorMessage }}</p>
    <el-alert v-if="catalogMessage" type="warning" :title="catalogMessage" :closable="false" />

    <section v-if="step === 0" aria-labelledby="model-step">
      <h2 id="model-step">{{ t('storeWorkbench.create.stepModel') }}</h2>
      <p class="store-muted">{{ t('storeWorkbench.create.modelHint') }}</p>
      <el-select
        v-if="catalogItems.length"
        v-model="form.goodsId"
        class="catalog-select store-tap"
        filterable
        fit-input-width
        popper-class="catalog-select-popper"
        :loading="workbench.busy"
        :placeholder="t('storeWorkbench.create.modelPlaceholder')"
        :no-data-text="t('storeWorkbench.create.noModels')"
        :filter-method="filterCatalog"
        @change="selectModel"
      >
        <el-option
          v-for="item in filteredCatalogItems"
          :key="String(item.goodsId)"
          :value="String(item.goodsId)"
          :label="modelName(item)"
        >
          <div class="catalog-option">
            <div class="catalog-option__top">
              <strong>{{ modelName(item) }}</strong>
              <span class="catalog-option__price">{{ formatPrice(item.price) }} {{ item.currency || 'MXN' }}</span>
            </div>
            <div v-if="item.model || item.configuration" class="catalog-option__meta">
              {{ [item.model, item.configuration].filter(Boolean).join(' · ') }}
            </div>
            <div v-if="item.colors?.length" class="catalog-option__meta">{{ item.colors.join(' · ') }}</div>
            <div class="catalog-option__bottom">
              <span v-if="hasMinDownPayment(item)">{{ t('storeWorkbench.create.minDownPayment') }}: {{ formatPrice(item.minDownPayment) }}</span>
              <el-tag v-if="item.source === 'FOAL'" size="small" type="info">{{ t('storeWorkbench.create.sourceFoal') }}</el-tag>
            </div>
          </div>
        </el-option>
      </el-select>
      <el-empty v-else-if="!workbench.busy" :description="t('storeWorkbench.create.noModels')" />

      <h3 class="create-subtitle">{{ t('storeWorkbench.order.payType') }}</h3>
      <el-radio-group v-model="form.payType" class="pay-type-options">
        <el-radio value="INSTALLMENT" border>{{ t('storeWorkbench.create.installmentHint') }}</el-radio>
        <el-radio value="FULL" border>{{ t('storeWorkbench.create.fullHint') }}</el-radio>
      </el-radio-group>
      <div class="store-actions create-actions">
        <el-button type="primary" class="store-tap" :disabled="!form.goodsId" @click="goNext">{{ t('storeWorkbench.action.next') }}</el-button>
      </div>
    </section>

    <el-form v-else-if="step === 1" ref="phoneFormRef" :model="form" :rules="phoneRules" label-position="top" @submit.prevent="goNextPhone">
      <h2>{{ t('storeWorkbench.create.stepPhone') }}</h2>
      <p class="store-muted">{{ t('storeWorkbench.create.phoneHint') }}</p>
      <div class="store-form-grid">
        <el-form-item :label="t('storeWorkbench.create.phone')" prop="customerPhone">
          <el-input v-model="form.customerPhone" inputmode="tel" autocomplete="off" @input="clearError" />
        </el-form-item>
        <el-form-item :label="t('storeWorkbench.create.phoneConfirm')" prop="customerPhoneConfirm">
          <el-input v-model="form.customerPhoneConfirm" inputmode="tel" autocomplete="off" @input="clearError" />
        </el-form-item>
      </div>
      <div class="store-actions create-actions">
        <el-button class="store-tap" @click="step = 0">{{ t('storeWorkbench.action.previous') }}</el-button>
        <el-button type="primary" class="store-tap" native-type="submit">{{ t('storeWorkbench.action.next') }}</el-button>
      </div>
    </el-form>

    <section v-else aria-labelledby="confirm-step">
      <h2 id="confirm-step">{{ t('storeWorkbench.create.stepConfirm') }}</h2>
      <dl class="create-summary">
        <dt>{{ t('storeWorkbench.order.goods') }}</dt><dd>{{ selectedModelName }}</dd>
        <dt>{{ t('storeWorkbench.order.payType') }}</dt><dd>{{ codeLabel('payType', form.payType) }}</dd>
        <dt>{{ t('storeWorkbench.create.phone') }}</dt><dd>{{ form.customerPhone.trim() }}</dd>
        <dt>{{ t('storeWorkbench.create.price') }}</dt><dd>{{ formatPrice(selectedItem?.price) }} {{ selectedItem?.currency || 'MXN' }}</dd>
      </dl>
      <p class="store-muted">{{ t('storeWorkbench.create.confirmHint') }}</p>
      <div class="store-actions create-actions">
        <el-button class="store-tap" :disabled="busy" @click="step = 1">{{ t('storeWorkbench.action.previous') }}</el-button>
        <el-button type="primary" class="store-tap" :loading="busy" :disabled="busy" @click="submit">{{ t('storeWorkbench.action.submitOrder') }}</el-button>
      </div>
    </section>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus/es';
import type { StoreCatalogItem } from '@/store/api/types';
import { STORE_BASE_PATH, STORE_CACHE_PREFIX } from '@/store/constants';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { useStoreSession } from '@/store/stores/session';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { formatStorePrice } from '@/store/utils/format';

const { t, locale } = useI18n();
const { codeLabel } = useStoreLabels();
const router = useRouter();
const session = useStoreSession();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const phoneFormRef = ref<ElFormInstance>();
const step = ref(0);
const busy = ref(false);
const errorMessage = ref('');
const draftRestored = ref(false);
const catalogQuery = ref('');
const form = reactive<{ goodsId: string; payType: 'FULL' | 'INSTALLMENT'; customerPhone: string; customerPhoneConfirm: string }>({
  goodsId: '',
  payType: 'INSTALLMENT',
  customerPhone: '',
  customerPhoneConfirm: ''
});
const stepLabels = ['storeWorkbench.create.stepModel', 'storeWorkbench.create.stepPhone', 'storeWorkbench.create.stepConfirm'];
const catalogItems = computed(() => workbench.catalog?.items || []);
const catalogMessage = computed(() => workbench.catalog?.message || '');
const filteredCatalogItems = computed(() => {
  const query = normalizeSearch(catalogQuery.value);
  if (!query) return catalogItems.value;
  return catalogItems.value.filter(item => normalizeSearch(catalogSearchText(item)).includes(query));
});
const selectedItem = computed(() => catalogItems.value.find(item => String(item.goodsId) === String(form.goodsId)));
const selectedModelName = computed(() => (selectedItem.value ? modelName(selectedItem.value) : '-'));
const phoneRules = computed(() => ({
  customerPhone: [{
    required: true,
    validator: (_rule: unknown, value: string, callback: (error?: Error) => void) => {
      const phone = (value || '').trim();
      if (!phone) return callback(new Error(t('storeWorkbench.create.phoneRequired')));
      if (!/^\+?[0-9][0-9\s-]{6,19}$/.test(phone)) return callback(new Error(t('storeWorkbench.create.phoneInvalid')));
      callback();
    },
    trigger: 'blur'
  }],
  customerPhoneConfirm: [{
    required: true,
    validator: (_rule: unknown, value: string, callback: (error?: Error) => void) => {
      const confirm = (value || '').trim();
      if (!confirm) return callback(new Error(t('storeWorkbench.create.phoneConfirmRequired')));
      if (confirm !== form.customerPhone.trim()) return callback(new Error(t('storeWorkbench.create.phoneMismatch')));
      callback();
    },
    trigger: 'blur'
  }]
}));

function draftKey(): string {
  return `${STORE_CACHE_PREFIX}draft:${session.currentStore?.storeId || ''}:${session.employee?.employeeId || ''}`;
}
function saveDraft(): void {
  if (typeof localStorage === 'undefined') return;
  if (!form.goodsId && !form.customerPhone && !form.customerPhoneConfirm) {
    localStorage.removeItem(draftKey());
    return;
  }
  localStorage.setItem(draftKey(), JSON.stringify({ ...form, savedAt: Date.now() }));
}
function restoreDraft(): void {
  if (typeof localStorage === 'undefined') return;
  try {
    const raw = localStorage.getItem(draftKey());
    if (!raw) return;
    const draft = JSON.parse(raw) as Partial<typeof form>;
    if (draft.goodsId) form.goodsId = String(draft.goodsId);
    if (draft.payType === 'FULL' || draft.payType === 'INSTALLMENT') form.payType = draft.payType;
    if (draft.customerPhone) form.customerPhone = draft.customerPhone;
    if (draft.customerPhoneConfirm) form.customerPhoneConfirm = draft.customerPhoneConfirm;
    draftRestored.value = Boolean(form.goodsId || form.customerPhone);
  } catch {
    localStorage.removeItem(draftKey());
  }
}
function clearDraft(): void {
  if (typeof localStorage !== 'undefined') localStorage.removeItem(draftKey());
}

function modelName(item: StoreCatalogItem): string {
  const lang = (locale.value || '').toLowerCase();
  if (lang.startsWith('zh')) return item.modelNameZh || item.modelNameEs || item.modelNameEn || item.model || '-';
  if (lang.startsWith('en')) return item.modelNameEn || item.modelNameEs || item.modelNameZh || item.model || '-';
  return item.modelNameEs || item.modelNameZh || item.modelNameEn || item.model || '-';
}
function normalizeSearch(value: string): string {
  return value.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLocaleLowerCase().trim();
}
function catalogSearchText(item: StoreCatalogItem): string {
  return [item.modelNameZh, item.modelNameEs, item.modelNameEn, item.model, item.configuration,
    ...(item.colors || [])].filter(Boolean).join(' ');
}
function filterCatalog(query: string): void {
  catalogQuery.value = query;
}
function formatPrice(value?: number | string | null): string {
  return formatStorePrice(value);
}
function hasMinDownPayment(item: StoreCatalogItem): boolean {
  return item.minDownPayment !== undefined && item.minDownPayment !== null && Number(item.minDownPayment) > 0;
}
function selectModel(goodsId: string): void {
  form.goodsId = goodsId;
  clearError();
  saveDraft();
}
function clearError(): void {
  errorMessage.value = '';
}
function goNext(): void {
  clearError();
  if (!form.goodsId) return;
  step.value = 1;
}
async function goNextPhone(): Promise<void> {
  clearError();
  if (!phoneFormRef.value) return;
  const valid = await phoneFormRef.value.validate().catch(() => false);
  if (!valid) return;
  step.value = 2;
}
async function loadCatalog(): Promise<void> {
  errorMessage.value = '';
  try { await workbench.loadCatalog(); } catch (error) {
    if (!(await handleStoreError(error))) errorMessage.value = error instanceof Error ? error.message : String(error);
  }
}
async function submit(): Promise<void> {
  if (busy.value) return;
  if (form.customerPhone.trim() !== form.customerPhoneConfirm.trim()) {
    step.value = 1;
    errorMessage.value = t('storeWorkbench.create.phoneMismatch');
    return;
  }
  busy.value = true;
  errorMessage.value = '';
  try {
    const receipt = await workbench.createAssistedOrder({
      goodsId: form.goodsId,
      quantity: 1,
      payType: form.payType,
      customerPhone: form.customerPhone.trim(),
      customerPhoneConfirm: form.customerPhoneConfirm.trim()
    });
    clearDraft();
    ElMessage.success(t('storeWorkbench.order.created'));
    workbench.resetOrderDraft();
    await router.push(`${STORE_BASE_PATH}/orders/${encodeURIComponent(receipt.orderNo)}/created`);
  } catch (error) {
    if (!(await handleStoreError(error))) errorMessage.value = error instanceof Error ? error.message : String(error);
  } finally { busy.value = false; }
}

watch(form, saveDraft, { deep: true });
onMounted(() => {
  workbench.resetOrderDraft();
  restoreDraft();
  void loadCatalog();
});
</script>

<style scoped>
.create-heading { justify-content: space-between; margin-bottom: 8px; }
.catalog-select { width: 100%; margin: 14px 0 4px; }
.catalog-option { display: grid; gap: 3px; padding: 4px 0; white-space: normal; }
.catalog-option__top, .catalog-option__bottom { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.catalog-option__top strong { font-size: 14px; overflow-wrap: anywhere; }
.catalog-option__price { color: var(--store-brand); font-weight: 700; }
.catalog-option__meta, .catalog-option__bottom { color: var(--store-muted); font-size: 12px; }
.create-subtitle { margin: 20px 0 8px; }
.pay-type-options { display: flex; flex-wrap: wrap; gap: 10px; }
.pay-type-options :deep(.el-radio) { margin: 0; height: auto; min-height: 44px; white-space: normal; }
.create-actions { margin-top: 20px; }
.create-summary { display: grid; grid-template-columns: minmax(100px, auto) minmax(0, 1fr); gap: 8px 16px; margin: 16px 0; }
.create-summary dd { margin: 0; overflow-wrap: anywhere; }
@media (max-width: 480px) { .create-summary { grid-template-columns: minmax(0, 1fr); } }
</style>
