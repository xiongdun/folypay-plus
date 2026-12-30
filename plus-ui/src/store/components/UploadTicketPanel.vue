<template>
  <section class="store-card">
    <h2>{{ t('storeWorkbench.ticket.title') }}</h2>
    <p class="store-muted">{{ t('storeWorkbench.ticket.hint') }}</p>
    <ol class="ticket-guide store-muted">
      <li>{{ t('storeWorkbench.upload.stepVin') }} — {{ t('storeWorkbench.upload.vinHint') }}</li>
      <li>{{ t('storeWorkbench.upload.stepPhotos') }} — {{ t('storeWorkbench.upload.photosHint') }}</li>
      <li>{{ t('storeWorkbench.upload.stepReview') }} — {{ t('storeWorkbench.upload.reviewHint') }}</li>
    </ol>
    <div v-if="ticket" class="ticket-body">
      <button
        v-if="hasQr"
        type="button"
        class="ticket-canvas-button"
        :aria-label="t('storeWorkbench.ticket.previewTitle')"
        @click="previewOpen = true"
      >
        <canvas ref="canvasRef" class="ticket-canvas" :aria-label="t('storeWorkbench.ticket.title')" />
      </button>
      <strong :class="hasQr ? 'store-success' : 'store-danger'">{{ stateLabel }}</strong>
      <span v-if="hasQr">{{ t('storeWorkbench.ticket.countdown', { time: formattedCountdown }) }}</span>
      <span>{{ t('storeWorkbench.ticket.generation') }}: {{ ticket.generation }}</span>
    </div>
    <div class="store-actions ticket-actions">
      <el-button type="primary" class="store-tap" :loading="busy" :disabled="disabled || busy" @click="generate">{{ ticket ? t('storeWorkbench.action.regenerate') : t('storeWorkbench.ticket.generate') }}</el-button>
      <el-button v-if="availability === 'AVAILABLE'" type="danger" plain class="store-tap" :disabled="busy" @click="revoke">{{ t('storeWorkbench.action.revoke') }}</el-button>
    </div>
    <el-dialog v-model="previewOpen" :title="t('storeWorkbench.ticket.previewTitle')" width="min(420px, 92vw)" append-to-body>
      <div class="ticket-preview">
        <img v-if="qrPreviewUrl" :src="qrPreviewUrl" :alt="t('storeWorkbench.ticket.qrAlt')" />
        <p class="store-muted">{{ t('storeWorkbench.ticket.previewHint') }}</p>
      </div>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import QRCode from 'qrcode';
import { useI18n } from 'vue-i18n';
import { ElMessage } from 'element-plus/es';
import { createUploadTicket, getCurrentUploadTicket, revokeUploadTicket } from '@/store/api';
import type { UploadTicket } from '@/store/api/types';
import { STORE_UPLOAD_PATH } from '@/store/constants';
import { shouldPollUploadTicket, ticketAvailability, ticketCountdown, ticketShowsQr } from '@/store/utils/ticket';
import { useStoreErrors } from '@/store/composables/useStoreErrors';

const props = defineProps<{ orderNo: string; disabled?: boolean }>();
const emit = defineEmits<{ refresh: [] }>();
const { t } = useI18n();
const router = useRouter();
const { handleStoreError } = useStoreErrors();
const ticket = ref<UploadTicket | null>(null);
const canvasRef = ref<HTMLCanvasElement>();
const qrPreviewUrl = ref('');
const previewOpen = ref(false);
const busy = ref(false);
const polling = ref(false);
const now = ref(Date.now());
let timer: ReturnType<typeof setInterval> | undefined;
let lastPoll = 0;
const availability = computed(() => ticketAvailability(ticket.value, now.value));
const hasQr = computed(() => ticketShowsQr(ticket.value, now.value));
const stateLabel = computed(() => {
  if (availability.value === 'AVAILABLE' && !hasQr.value) return t('storeWorkbench.ticket.regenerateRequired');
  return t(`storeWorkbench.ticket.${availability.value === 'AVAILABLE' ? 'active' : availability.value.toLowerCase()}`);
});
const countdown = computed(() => ticket.value ? ticketCountdown(ticket.value.expiresAt, now.value, ticket.value.expiresAtEpochMs) : 0);
const formattedCountdown = computed(() => `${Math.floor(countdown.value / 60)}:${String(countdown.value % 60).padStart(2, '0')}`);

async function renderCode(): Promise<void> {
  if (!ticket.value?.ticket || !canvasRef.value || availability.value !== 'AVAILABLE') return;
  const uploadUrl = new URL(router.resolve(STORE_UPLOAD_PATH).href, window.location.origin);
  uploadUrl.searchParams.set('ticket', ticket.value.ticket);
  await QRCode.toCanvas(canvasRef.value, uploadUrl.toString(), { width: 260, margin: 1, errorCorrectionLevel: 'M' });
  qrPreviewUrl.value = canvasRef.value.toDataURL('image/png');
}

async function refreshTicket(): Promise<void> {
  if (polling.value || busy.value) return;
  polling.value = true;
  try {
    const response = await getCurrentUploadTicket(props.orderNo);
    const current = response.data;
    if (current.status === 'NONE' || !current.expiresAt || !current.generation) {
      ticket.value = null;
      return;
    }
    const previous = ticket.value;
    // 原始 ticket 只在出码响应中短暂持有，刷新页面后绝不从状态接口猜测。
    const rawTicket = previous?.generation === current.generation && current.status === 'NEW' ? previous.ticket : '';
    ticket.value = {
      orderNo: props.orderNo,
      ticket: rawTicket,
      status: current.status,
      generation: current.generation,
      expiresAt: current.expiresAt,
      expiresAtEpochMs: current.expiresAtEpochMs
    };
    now.value = Date.now();
    await nextTick();
    await renderCode();
  } catch (error) { await handleStoreError(error); }
  finally { polling.value = false; }
}

async function generate(): Promise<void> {
  if (busy.value || props.disabled) return;
  busy.value = true;
  try {
    const response = await createUploadTicket(props.orderNo);
    ticket.value = { ...response.data, orderNo: props.orderNo, status: 'NEW' };
    now.value = Date.now();
    await nextTick();
    await renderCode();
  } catch (error) { await handleStoreError(error); }
  finally { busy.value = false; }
}

async function revoke(): Promise<void> {
  if (!ticket.value || busy.value) return;
  busy.value = true;
  try {
    await revokeUploadTicket(props.orderNo);
    ticket.value = { ...ticket.value, ticket: '', status: 'REVOKED', revokedAt: new Date().toISOString() };
    ElMessage.success(t('storeWorkbench.ticket.revokedOk'));
  } catch (error) { await handleStoreError(error); }
  finally { busy.value = false; }
}

watch(availability, value => {
  if (value === 'AVAILABLE') return;
  if (canvasRef.value) canvasRef.value.width = 0;
  qrPreviewUrl.value = '';
  previewOpen.value = false;
});
onMounted(async () => {
  await refreshTicket();
  timer = setInterval(() => {
    now.value = Date.now();
    if (shouldPollUploadTicket(ticket.value, now.value) && now.value - lastPoll >= 5000) {
      lastPoll = now.value;
      void refreshTicket();
      emit('refresh');
    }
  }, 1000);
});
onBeforeUnmount(() => { if (timer) clearInterval(timer); });
</script>

<style scoped>
.ticket-body { display: grid; justify-items: start; gap: 8px; margin: 16px 0; }
.ticket-guide { margin: 8px 0 0; padding-left: 20px; display: grid; gap: 4px; }
.ticket-canvas-button { padding: 0; border: 0; border-radius: 10px; background: transparent; cursor: zoom-in; }
.ticket-canvas-button:focus-visible { outline: 2px solid var(--store-brand); outline-offset: 4px; }
.ticket-canvas { display: block; width: min(260px, 100%); height: auto; }
.ticket-actions { margin-top: 16px; }
.ticket-preview { display: grid; justify-items: center; gap: 12px; }
.ticket-preview img { display: block; width: min(340px, 100%); height: auto; }
.ticket-preview p { margin: 0; text-align: center; }
</style>
