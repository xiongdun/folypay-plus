<template>
  <div v-loading="workbench.busy">
    <section class="store-card">
      <div class="store-actions created-heading">
        <div>
          <h1>{{ t('storeWorkbench.created.title') }}</h1>
          <p class="store-muted">{{ t('storeWorkbench.created.subtitle') }}</p>
        </div>
        <el-tag type="warning">{{ t('storeWorkbench.created.pendingCustomer') }}</el-tag>
      </div>

      <template v-if="order">
        <dl class="detail-fields">
          <dt>{{ t('storeWorkbench.order.orderNo') }}</dt><dd><strong>{{ order.orderNo }}</strong></dd>
          <dt>{{ t('storeWorkbench.order.goods') }}</dt><dd>{{ goodsDisplay }}</dd>
          <dt>{{ t('storeWorkbench.order.payType') }}</dt><dd>{{ codeLabel('payType', order.payType) }}</dd>
          <dt>{{ t('storeWorkbench.create.phone') }}</dt><dd>{{ order.customerPhone }}</dd>
          <dt>{{ t('storeWorkbench.created.amount') }}</dt><dd>{{ formatStorePrice(order.totalAmount) }} {{ currency }}</dd>
        </dl>

        <div class="created-qr-panel">
          <canvas ref="qrCanvasRef" class="created-qr" :aria-label="t('storeWorkbench.created.qrLabel')" />
          <div class="created-link-block">
            <h2>{{ t('storeWorkbench.created.linkTitle') }}</h2>
            <p class="store-muted">{{ t('storeWorkbench.created.linkHint') }}</p>
            <el-input :model-value="claimUrl" readonly class="created-link-input" />
            <div class="store-actions created-actions">
              <el-button type="primary" class="store-tap" @click="copyLink">{{ t('storeWorkbench.created.copyLink') }}</el-button>
              <el-button class="store-tap" plain tag="a" :href="claimUrl" target="_blank" rel="noopener">{{ t('storeWorkbench.created.openLink') }}</el-button>
              <el-button v-if="appDownloadUrl" class="store-tap" plain tag="a" :href="appDownloadUrl" target="_blank" rel="noopener">{{ t('storeWorkbench.created.downloadApp') }}</el-button>
            </div>
            <p v-if="copyMessage" class="store-success" role="status">{{ copyMessage }}</p>
            <p v-if="copyError" class="store-error" role="alert">{{ copyError }}</p>
          </div>
        </div>

        <section class="created-steps">
          <h2>{{ t('storeWorkbench.created.stepsTitle') }}</h2>
          <ol>
            <li>{{ t('storeWorkbench.created.step1') }}</li>
            <li>{{ t('storeWorkbench.created.step2') }}</li>
            <li>{{ t('storeWorkbench.created.step3') }}</li>
          </ol>
          <p class="store-muted">{{ t('storeWorkbench.created.noPrefill') }}</p>
        </section>

        <div class="store-actions created-actions">
          <el-button type="primary" class="store-tap" @click="openDetail">{{ t('storeWorkbench.created.viewDetail') }}</el-button>
          <el-button class="store-tap" @click="load">{{ t('storeWorkbench.action.refresh') }}</el-button>
        </div>
      </template>
      <el-empty v-else-if="!workbench.busy" :description="t('storeWorkbench.created.loadFailed')" />
      <div class="store-actions created-actions">
        <el-button class="store-tap" @click="backToCreate">{{ t('storeWorkbench.created.backToCreate') }}</el-button>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import QRCode from 'qrcode';
import { useI18n } from 'vue-i18n';
import { STORE_BASE_PATH } from '@/store/constants';
import { useStoreErrors } from '@/store/composables/useStoreErrors';
import { useStoreLabels } from '@/store/composables/useStoreLabels';
import { useStoreWorkbench } from '@/store/stores/workbench';
import { formatStorePrice } from '@/store/utils/format';
import { localizedGoodsName } from '@/store/utils/order';

const props = defineProps<{ orderNo: string }>();
const { t, locale } = useI18n();
const { codeLabel } = useStoreLabels();
const router = useRouter();
const workbench = useStoreWorkbench();
const { handleStoreError } = useStoreErrors();
const qrCanvasRef = ref<HTMLCanvasElement>();
const copyMessage = ref('');
const copyError = ref('');
const order = computed(() => (workbench.assistedResult?.order?.orderNo === props.orderNo ? workbench.assistedResult.order : null));
const claimUrl = computed(() => workbench.assistedResult?.claimUrl || '');
const appDownloadUrl = computed(() => workbench.assistedResult?.appDownloadUrl || '');
const currency = computed(() => 'MXN');
const goodsDisplay = computed(() => {
  const current = order.value;
  if (!current) return '-';
  const name = localizedGoodsName(current, locale.value);
  return name || '-';
});

async function renderQr(): Promise<void> {
  if (!claimUrl.value || !qrCanvasRef.value) return;
  await nextTick();
  if (!qrCanvasRef.value || !claimUrl.value) return;
  try {
    await QRCode.toCanvas(qrCanvasRef.value, claimUrl.value, { width: 220, margin: 1, errorCorrectionLevel: 'M' });
  } catch {
    copyError.value = t('storeWorkbench.created.qrFailed');
  }
}

async function load(): Promise<void> {
  copyError.value = '';
  try {
    const result = await workbench.loadAssistedResult(props.orderNo);
    if (result) await renderQr();
  } catch (error) {
    if (!(await handleStoreError(error))) {
      copyError.value = error instanceof Error ? error.message : String(error);
    }
  }
}

async function copyLink(): Promise<void> {
  copyMessage.value = '';
  copyError.value = '';
  if (!claimUrl.value) return;
  try {
    if (typeof navigator !== 'undefined' && navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(claimUrl.value);
    } else if (typeof document !== 'undefined') {
      const input = document.createElement('textarea');
      input.value = claimUrl.value;
      input.setAttribute('readonly', '');
      input.style.position = 'absolute';
      input.style.left = '-9999px';
      document.body.appendChild(input);
      input.select();
      document.execCommand('copy');
      document.body.removeChild(input);
    }
    copyMessage.value = t('storeWorkbench.created.copied');
  } catch {
    copyError.value = t('storeWorkbench.created.copyFailed');
  }
}

async function openDetail(): Promise<void> {
  await router.push(`${STORE_BASE_PATH}/orders/${encodeURIComponent(props.orderNo)}`);
}
async function backToCreate(): Promise<void> {
  await router.push(`${STORE_BASE_PATH}/orders/new`);
}

watch(claimUrl, () => { void renderQr(); });
onMounted(load);
</script>

<style scoped>
.created-heading { justify-content: space-between; margin-bottom: 16px; }
.detail-fields { display: grid; grid-template-columns: minmax(100px, auto) minmax(0, 1fr); gap: 8px 16px; }
.detail-fields dd { margin: 0; overflow-wrap: anywhere; }
.created-qr-panel { display: flex; gap: 20px; flex-wrap: wrap; align-items: flex-start; margin: 20px 0; padding: 16px; border: 1px solid var(--store-border); border-radius: 12px; background: #f8fafc; }
.created-qr { width: 220px; height: 220px; max-width: 100%; background: #fff; border-radius: 8px; }
.created-link-block { flex: 1 1 280px; min-width: 0; display: grid; gap: 8px; }
.created-link-input { width: 100%; }
.created-actions { margin-top: 12px; }
.created-steps { margin-top: 16px; }
.created-steps ol { margin: 8px 0; padding-left: 20px; line-height: 1.7; }
@media (max-width: 480px) {
  .detail-fields { grid-template-columns: minmax(0, 1fr); }
  .created-qr-panel { padding: 12px; }
  .created-qr { width: 100%; height: auto; }
}
</style>
