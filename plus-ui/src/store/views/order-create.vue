<template>
  <section class="store-card">
    <h1>{{ t('storeWorkbench.order.createTitle') }}</h1>
    <p class="store-muted">{{ session.currentStore?.storeName }} · {{ session.employee?.employeeName }}</p>
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
      <div class="store-form-grid">
        <el-form-item :label="t('storeWorkbench.order.goodsId')" prop="goodsId"><el-input v-model="form.goodsId" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.order.quantity')" prop="quantity"><el-input-number v-model="form.quantity" :min="1" :max="1" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.order.customerName')" prop="customerName"><el-input v-model="form.customerName" autocomplete="off" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.order.phone')" prop="customerPhone"><el-input v-model="form.customerPhone" autocomplete="off" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.order.documentType')" prop="documentType"><el-select v-model="form.documentType"><el-option label="INE" value="INE" /><el-option label="PASSPORT" value="PASSPORT" /></el-select></el-form-item>
        <el-form-item :label="t('storeWorkbench.order.documentNumber')" prop="documentNumber"><el-input v-model="form.documentNumber" autocomplete="off" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.order.downPayment')" prop="downPayment"><el-input-number v-model="form.downPayment" :min="0" :precision="2" /></el-form-item>
        <el-form-item :label="t('storeWorkbench.order.installmentTerm')" prop="installmentTerm"><el-select v-model="form.installmentTerm"><el-option v-for="term in [6, 12, 18, 24, 36, 48]" :key="term" :label="String(term)" :value="term" /></el-select></el-form-item>
        <el-form-item :label="t('storeWorkbench.order.vin')" prop="vin"><el-input v-model="form.vin" maxlength="17" show-word-limit @input="form.vin = normalizeVin(form.vin)" /></el-form-item>
      </div>
      <p v-if="errorMessage" class="store-error" role="alert">{{ errorMessage }}</p>
      <div class="store-actions">
        <el-button type="primary" native-type="submit" class="store-tap" :loading="busy" :disabled="busy">{{ t('storeWorkbench.action.submitOrder') }}</el-button>
        <el-button class="store-tap" :disabled="busy" @click="router.back()">{{ t('storeWorkbench.action.cancel') }}</el-button>
      </div>
    </el-form>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus/es';
import { STORE_BASE_PATH } from '@/store/constants';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreSession } from '@/store/stores/session';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { isValidVin, normalizeVin } from '@/store/utils/evidence';

const { t } = useI18n();
const router = useRouter();
const session = useStoreSession();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const formRef = ref<ElFormInstance>();
const busy = ref(false);
const errorMessage = ref('');
const form = reactive({ goodsId: '', quantity: 1, customerName: '', customerPhone: '', documentType: 'INE', documentNumber: '', downPayment: 0, installmentTerm: 12, vin: '' });
const rules = computed(() => ({
  goodsId: [{ required: true, message: t('storeWorkbench.order.goodsId'), trigger: 'blur' }],
  customerName: [{ required: true, message: t('storeWorkbench.order.customerName'), trigger: 'blur' }],
  customerPhone: [{ required: true, message: t('storeWorkbench.order.phone'), trigger: 'blur' }],
  documentType: [{ required: true, message: t('storeWorkbench.order.documentType'), trigger: 'change' }],
  documentNumber: [{ required: true, message: t('storeWorkbench.order.documentNumber'), trigger: 'blur' }],
  vin: [{ required: true, validator: (_rule: unknown, value: string, callback: (error?: Error) => void) => callback(isValidVin(value) ? undefined : new Error(t('storeWorkbench.evidence.invalidVin'))), trigger: 'blur' }]
}));

async function submit(): Promise<void> {
  if (busy.value || !formRef.value) return;
  if (!(await formRef.value.validate().catch(() => false))) return;
  busy.value = true;
  errorMessage.value = '';
  try {
    const receipt = await workbench.createAssistedOrder({
      ...form,
      goodsId: form.goodsId.trim(),
      customerName: form.customerName.trim(),
      customerPhone: form.customerPhone.trim(),
      documentNumber: form.documentNumber.trim(),
      vin: normalizeVin(form.vin)
    });
    ElMessage.success(t('storeWorkbench.order.created'));
    await router.push(`${STORE_BASE_PATH}/orders/${encodeURIComponent(receipt.orderNo)}`);
  } catch (error) {
    if (!(await handleStoreError(error))) errorMessage.value = error instanceof Error ? error.message : String(error);
  } finally { busy.value = false; }
}
onMounted(() => workbench.resetOrderDraft());
</script>
