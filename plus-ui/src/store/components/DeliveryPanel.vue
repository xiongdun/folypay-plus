<template>
  <section class="store-card">
    <h2>{{ t('storeWorkbench.delivery.title') }}</h2>
    <div v-if="delivery" class="delivery-state" role="status">
      <el-tag :type="delivery.status === 'SUCCESS' ? 'success' : delivery.status === 'FAILED' ? 'danger' : 'warning'">{{ codeLabel('deliveryStatus', delivery.status) }}</el-tag>
      <p>{{ t(`storeWorkbench.delivery.${stateMessage}`) }}</p>
      <p class="store-muted">{{ t('storeWorkbench.delivery.requestId') }}: {{ delivery.deliveryRequestId }}</p>
      <p v-if="delivery.evidenceVersion">{{ t('storeWorkbench.delivery.evidenceVersion') }}: {{ delivery.evidenceVersion }}</p>
      <p v-if="workbench.deliveryMissing">{{ t('storeWorkbench.delivery.missingRecord') }}</p>
      <strong v-if="repayment" class="store-success">{{ t('storeWorkbench.delivery.repayment') }}</strong>
      <strong v-else-if="delivery.status === 'SUCCESS'" class="store-danger">{{ t('storeWorkbench.delivery.notRepayment') }}</strong>
      <p v-if="delivery.status === 'SUCCESS'" class="store-muted">{{ t('storeWorkbench.delivery.cannotCancel') }}</p>
    </div>

    <template v-if="workbench.precheck">
      <p v-if="workbench.precheck.canDeliver" class="store-success">{{ t('storeWorkbench.delivery.ready') }}</p>
      <div v-if="workbench.precheck.missingItems.length" class="delivery-reasons"><strong>{{ t('storeWorkbench.delivery.missing') }}</strong><ul><li v-for="item in workbench.precheck.missingItems" :key="item">{{ codeLabel('missing', item) }}</li></ul></div>
      <div v-if="workbench.precheck.blockers.length" class="delivery-reasons"><strong>{{ t('storeWorkbench.delivery.blockers') }}</strong><ul><li v-for="item in workbench.precheck.blockers" :key="item">{{ codeLabel('blocker', item) }}</li></ul></div>
    </template>

    <div class="store-actions">
      <el-button v-if="canPrepare" type="primary" plain class="store-tap" :loading="workbench.busy" @click="prepare">{{ prepareLabel }}</el-button>
      <el-button v-if="shouldRecover" class="store-tap" :loading="workbench.recovering" @click="recover(false)">{{ t('storeWorkbench.action.refresh') }}</el-button>
      <el-button v-if="canForceRecover" type="warning" class="store-tap" :disabled="workbench.recovering" @click="recover(true)">{{ t('storeWorkbench.action.recover') }}</el-button>
    </div>

    <el-dialog v-model="workbench.confirmationOpen" :title="t('storeWorkbench.delivery.title')" width="min(520px, 92vw)" :close-on-click-modal="false" :close-on-press-escape="!submitting" :show-close="!submitting" @close="cancel">
      <p>{{ t('storeWorkbench.delivery.second') }}</p>
      <p v-if="workbench.precheck?.evidenceVersion">{{ t('storeWorkbench.delivery.evidenceVersion') }}: {{ workbench.precheck.evidenceVersion }}</p>
      <template #footer>
        <el-button class="store-tap" :disabled="submitting" @click="cancel">{{ t('storeWorkbench.action.cancel') }}</el-button>
        <el-button type="danger" class="store-tap" :loading="submitting" @click="confirm">{{ t('storeWorkbench.delivery.submit') }}</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { useI18n } from 'vue-i18n';
import { ElMessage, ElMessageBox } from 'element-plus/es';
import type { StoreOrder } from '@/store/api/types';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { canShowRepayment } from '@/store/utils/progress';
import { canPrepareDelivery, shouldPollDelivery } from '@/store/utils/delivery';

const props = defineProps<{ order: StoreOrder }>();
const { t } = useI18n();
const { codeLabel } = useStoreLabels();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const firstAccepted = ref(false);
const submitting = ref(false);
let pollTimer: ReturnType<typeof setInterval> | undefined;
const delivery = computed(() => props.order.delivery);
const repayment = computed(() => canShowRepayment(props.order));
const shouldRecover = computed(() => shouldPollDelivery(delivery.value, workbench.deliveryMissing));
const canPrepare = computed(() => canPrepareDelivery(delivery.value, workbench.deliveryMissing));
const canForceRecover = computed(() => delivery.value?.status === 'UNKNOWN' && !workbench.deliveryMissing);
const prepareLabel = computed(() => (delivery.value?.status === 'FAILED' || workbench.deliveryMissing) ? t('storeWorkbench.action.retry') : t('storeWorkbench.delivery.precheck'));
const stateMessage = computed(() => {
  if (repayment.value) return 'repayment';
  if (delivery.value?.status === 'SUCCESS') return 'success';
  if (delivery.value?.status === 'FAILED' || delivery.value?.status === 'UNKNOWN') return 'failed';
  return 'processing';
});

async function prepare(): Promise<void> {
  try {
    const ready = await workbench.prepareDelivery();
    if (!ready) return;
    await ElMessageBox.confirm(t('storeWorkbench.delivery.first'), t('storeWorkbench.delivery.title'), {
      confirmButtonText: t('storeWorkbench.action.confirm'), cancelButtonText: t('storeWorkbench.action.cancel'), type: 'warning'
    });
    firstAccepted.value = true;
    workbench.openDeliveryConfirmation(firstAccepted.value);
  } catch (error) {
    if (error === 'cancel' || error === 'close') {
      firstAccepted.value = false;
      ElMessage.info(t('storeWorkbench.delivery.cancelled'));
      return;
    }
    await handleStoreError(error);
  }
}

function cancel(): void {
  if (submitting.value) return;
  firstAccepted.value = false;
  workbench.cancelDeliveryConfirmation();
  ElMessage.info(t('storeWorkbench.delivery.cancelled'));
}

async function confirm(): Promise<void> {
  if (submitting.value) return;
  submitting.value = true;
  try {
    const action = workbench.confirmDelivery();
    if (action) await action;
  } catch (error) { await handleStoreError(error); }
  finally { submitting.value = false; }
}

async function recover(force: boolean): Promise<void> {
  try { await workbench.recoverDelivery(force); } catch (error) { await handleStoreError(error); }
}

watch(shouldRecover, value => {
  if (pollTimer) clearInterval(pollTimer);
  pollTimer = undefined;
  if (value) pollTimer = setInterval(() => { if (!workbench.recovering) void recover(false); }, 5000);
}, { immediate: true });
onMounted(() => { if (shouldRecover.value) void recover(false); });
onBeforeUnmount(() => { if (pollTimer) clearInterval(pollTimer); });
</script>

<style scoped>
.delivery-state { margin: 16px 0; padding: 12px; border-radius: 8px; background: #f8fafc; }
.delivery-reasons { color: var(--store-danger); }
</style>
