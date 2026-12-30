<template>
  <el-dialog
    :model-value="modelValue"
    :title="t('storeWorkbench.pickup.title')"
    width="min(600px, 94vw)"
    :close-on-click-modal="false"
    :close-on-press-escape="!busy"
    :show-close="!busy"
    @update:model-value="value => emit('update:modelValue', value)"
  >
    <div class="pickup-summary">
      <h3>{{ t('storeWorkbench.pickup.summary') }}</h3>
      <dl class="detail-fields">
        <dt>{{ t('storeWorkbench.order.orderNo') }}</dt><dd>{{ order.orderNo }}</dd>
        <dt>{{ t('storeWorkbench.order.customer') }}</dt><dd>{{ order.customerName || '-' }}</dd>
        <dt>{{ t('storeWorkbench.order.phone') }}</dt><dd>{{ order.customerPhone }}</dd>
        <dt>{{ t('storeWorkbench.order.goods') }}</dt><dd>{{ goodsDisplay }}</dd>
        <dt>{{ t('storeWorkbench.order.payType') }}</dt><dd>{{ codeLabel('payType', order.payType) }}</dd>
        <dt>{{ t('storeWorkbench.created.amount') }}</dt><dd>{{ formatStorePrice(order.totalAmount) }} MXN</dd>
        <dt v-if="order.payType === 'INSTALLMENT'">{{ t('storeWorkbench.pickup.planAmount') }}</dt>
        <dd v-if="order.payType === 'INSTALLMENT'">
          {{ t('storeWorkbench.pickup.planSummary', {
            down: formatStorePrice(order.downPayment),
            amount: formatStorePrice(order.installmentAmount),
            term: order.installmentTerm || '-'
          }) }}
        </dd>
        <dt>{{ t('storeWorkbench.pickup.curpLast4') }}</dt>
        <dd>{{ order.curpLast4 || t('storeWorkbench.pickup.curpMissing') }}</dd>
      </dl>
      <p v-if="order.vin" class="store-muted">{{ t('storeWorkbench.pickup.existingVin', { vin: order.vin }) }}</p>
      <p class="store-muted">{{ t('storeWorkbench.pickup.vinPhotoStatus', { status: order.evidence?.images?.VIN ? t('storeWorkbench.evidence.uploaded') : t('storeWorkbench.evidence.notCaptured') }) }}</p>
      <div v-if="precheck && !precheck.canDeliver" class="pickup-blockers" role="alert">
        <strong>{{ t('storeWorkbench.delivery.blockers') }}</strong>
        <ul v-if="precheck.blockers.length">
          <li v-for="item in precheck.blockers" :key="item">{{ codeLabel('blocker', item) }}</li>
        </ul>
        <ul v-if="precheck.missingItems.length">
          <li v-for="item in precheck.missingItems" :key="item">{{ codeLabel('missing', item) }}</li>
        </ul>
      </div>
    </div>

    <el-form label-position="top" class="pickup-form" @submit.prevent="submit">
      <el-form-item :label="t('storeWorkbench.pickup.vin')" required :error="vinError">
        <el-input
          v-model="form.vin"
          maxlength="17"
          show-word-limit
          autocomplete="off"
          :placeholder="t('storeWorkbench.pickup.vinPlaceholder')"
          @input="onVinInput"
        />
        <p class="store-muted pickup-hint">{{ t('storeWorkbench.pickup.vinHint') }}</p>
      </el-form-item>

      <label class="pickup-contact-toggle">
        <el-checkbox v-model="showEmergencyContact">{{ t('storeWorkbench.pickup.addEmergencyContact') }}</el-checkbox>
      </label>
      <template v-if="showEmergencyContact">
        <div class="store-form-grid">
          <el-form-item :label="t('storeWorkbench.evidence.contactName')">
            <el-input v-model="form.emergencyContactName" autocomplete="off" />
          </el-form-item>
          <el-form-item :label="t('storeWorkbench.evidence.contactPhone')">
            <el-input v-model="form.emergencyContactPhone" inputmode="tel" autocomplete="off" />
          </el-form-item>
          <el-form-item :label="t('storeWorkbench.evidence.contactRelationship')">
            <el-input v-model="form.emergencyContactRelationship" autocomplete="off" />
          </el-form-item>
        </div>
      </template>

      <el-checkbox v-model="form.identityConfirmed" class="pickup-confirm-check">{{ t('storeWorkbench.pickup.identityConfirmed') }}</el-checkbox>
      <el-checkbox v-model="form.downPaymentConfirmed" class="pickup-confirm-check">{{ t('storeWorkbench.pickup.downPaymentConfirmed') }}</el-checkbox>

      <p v-if="errorMessage" class="store-error" role="alert">{{ errorMessage }}</p>
    </el-form>

    <template #footer>
      <el-button class="store-tap" :disabled="busy" @click="close">{{ t('storeWorkbench.action.cancel') }}</el-button>
      <el-button type="primary" class="store-tap" :loading="busy" :disabled="busy" @click="submit">
        {{ errorMessage ? t('storeWorkbench.action.retry') : t('storeWorkbench.pickup.submit') }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import type { DeliveryCheck, StoreOrder } from '@/store/api/types';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { isValidVin, normalizeVin } from '@/store/utils/evidence';
import { formatStorePrice } from '@/store/utils/format';
import { createStoreRequestId } from '@/store/utils/idempotency';
import { localizedGoodsName } from '@/store/utils/order';

const props = defineProps<{
  modelValue: boolean;
  order: StoreOrder;
  precheck?: DeliveryCheck | null;
}>();
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; confirmed: [delivery: { status: string }] }>();
const { t, locale } = useI18n();
const { codeLabel } = useStoreLabels();
const workbench = useStoreWorkbench();
const busy = ref(false);
const errorMessage = ref('');
const vinError = ref('');
const showEmergencyContact = ref(false);
const form = reactive({
  vin: '',
  identityConfirmed: false,
  downPaymentConfirmed: false,
  emergencyContactName: '',
  emergencyContactPhone: '',
  emergencyContactRelationship: ''
});
let deliveryRequestId = '';
const goodsDisplay = computed(() => localizedGoodsName(props.order, locale.value) || '-');

function resetRequest(): void {
  deliveryRequestId = createStoreRequestId('delivery');
  errorMessage.value = '';
  vinError.value = '';
  form.vin = '';
  form.identityConfirmed = false;
  form.downPaymentConfirmed = false;
  form.emergencyContactName = '';
  form.emergencyContactPhone = '';
  form.emergencyContactRelationship = '';
  showEmergencyContact.value = false;
}

function onVinInput(): void {
  form.vin = normalizeVin(form.vin);
  vinError.value = '';
  errorMessage.value = '';
}

function close(): void {
  if (busy.value) return;
  emit('update:modelValue', false);
}

async function submit(): Promise<void> {
  if (busy.value) return;
  errorMessage.value = '';
  vinError.value = '';
  form.vin = normalizeVin(form.vin);
  if (!isValidVin(form.vin)) {
    vinError.value = t('storeWorkbench.evidence.invalidVin');
    return;
  }
  if (!form.identityConfirmed || !form.downPaymentConfirmed) {
    errorMessage.value = t('storeWorkbench.pickup.confirmBoth');
    return;
  }
  if (!deliveryRequestId) deliveryRequestId = createStoreRequestId('delivery');
  busy.value = true;
  try {
    const delivery = await workbench.submitPickup(props.order.orderNo, {
      deliveryRequestId,
      expectedVersion: props.precheck?.evidenceVersion,
      vin: form.vin,
      identityConfirmed: form.identityConfirmed,
      downPaymentConfirmed: form.downPaymentConfirmed,
      emergencyContactName: showEmergencyContact.value ? form.emergencyContactName.trim() : undefined,
      emergencyContactPhone: showEmergencyContact.value ? form.emergencyContactPhone.trim() : undefined,
      emergencyContactRelationship: showEmergencyContact.value ? form.emergencyContactRelationship.trim() : undefined
    });
    emit('confirmed', delivery);
    emit('update:modelValue', false);
  } catch (error) {
    // FOAL VIN 校验失败时保持弹窗与已填内容，允许核对钢印后直接修改 VIN 重试。
    errorMessage.value = error instanceof Error ? error.message : String(error);
  } finally {
    busy.value = false;
  }
}

watch(() => props.modelValue, value => {
  if (value) resetRequest();
});
</script>

<style scoped>
.pickup-summary { margin-bottom: 12px; }
.pickup-blockers { margin-top: 10px; padding: 10px; border-radius: 8px; background: #fff7e6; color: #7a4b00; }
.pickup-blockers ul { margin: 6px 0 0; padding-left: 20px; }
.pickup-summary h3 { margin: 0 0 8px; }
.detail-fields { display: grid; grid-template-columns: minmax(100px, auto) minmax(0, 1fr); gap: 6px 14px; margin: 0; }
.detail-fields dd { margin: 0; overflow-wrap: anywhere; }
.pickup-hint { margin: 4px 0 0; font-size: 12px; }
.pickup-form { margin-top: 12px; }
.pickup-contact-toggle { display: block; margin-bottom: 8px; }
.pickup-confirm-check { display: flex; align-items: flex-start; height: auto; margin: 10px 0; white-space: normal; }
.pickup-confirm-check :deep(.el-checkbox__input) { margin-top: 3px; }
.pickup-confirm-check :deep(.el-checkbox__label) { white-space: normal; line-height: 1.5; }
@media (max-width: 480px) { .detail-fields { grid-template-columns: minmax(0, 1fr); } }
</style>
